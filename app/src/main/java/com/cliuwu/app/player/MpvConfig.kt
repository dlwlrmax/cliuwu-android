package com.cliuwu.app.player

import com.cliuwu.app.data.addon.Subtitle
import com.cliuwu.app.data.repository.SubtitleOption
import java.io.File
import java.io.InputStream
import java.util.Locale

data class SubtitleStyle(
    val fontSize: Int = 55,
    val fontFamily: String = "sans-serif",
    val color: String = "#FFFFFF",
    val outlineSize: Double = 3.0,
    val position: Int = 90,
    val bold: Boolean = false,
    val italic: Boolean = false,
)

data class MpvOptions(
    val userAgent: String?,
    val httpHeaderFields: String?,
    val startSeconds: Double?,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val playbackSpeed: Double = 1.0,
    val hardwareDecoding: Boolean = true,
)

data class SubtitleCommand(
    val url: String,
    val flags: String,
    val label: String,
    val lang: String,
) {
    fun toMpvArgs(): List<String> = listOf("sub-add", url, flags, label, lang)
}

object MpvConfig {
    const val MAX_SUBTITLE_TRACKS = 8

    private val headerNamePattern = Regex("^[!#$%&'*+.^_`|~0-9A-Za-z-]+$")

    fun options(
        headers: Map<String, String>,
        resumePositionMs: Long,
        subtitleStyle: SubtitleStyle = SubtitleStyle(),
        playbackSpeed: Double = 1.0,
        hardwareDecoding: Boolean = true,
    ): MpvOptions {
        var userAgent: String? = null
        val headerFields = mutableListOf<String>()

        for ((rawName, rawValue) in headers) {
            val name = rawName.trim()
            val value = rawValue.trim()
            if (!headerNamePattern.matches(name) || value.isEmpty()) continue
            if (value.contains('\r') || value.contains('\n') || value.contains('\u0000')) continue

            if (name.equals("User-Agent", ignoreCase = true)) {
                userAgent = value
                continue
            }
            // mpv parses string lists on commas; a backslash escapes the separator.
            val escapedValue = value.replace("\\", "\\\\").replace(",", "\\,")
            headerFields += "$name: $escapedValue"
        }

        return MpvOptions(
            userAgent = userAgent,
            httpHeaderFields = headerFields.joinToString(",").ifEmpty { null },
            startSeconds = PlaybackResume.startSeconds(resumePositionMs),
            subtitleStyle = subtitleStyle,
            playbackSpeed = playbackSpeed.coerceIn(0.25, 3.0),
            hardwareDecoding = hardwareDecoding,
        )
    }

    private val allowedFonts = setOf(
        "sans-serif",
        "sans-serif-condensed",
        "serif",
        "serif-monospace",
        "monospace",
        "cursive",
        "casual",
        "sans-serif-smallcaps",
        "itim",
    )

    fun bundledFontsDir(filesDir: File): File = File(filesDir, "mpv/fonts")

    fun mpvFontFamily(fontFamily: String): String = when (normalizeFontFamily(fontFamily)) {
        "sans-serif-condensed" -> "Roboto Condensed"
        "serif-monospace" -> "Cutive Mono"
        "cursive" -> "Dancing Script"
        "casual" -> "Coming Soon"
        "sans-serif-smallcaps" -> "Carrois Gothic SC"
        "itim" -> "Itim"
        else -> normalizeFontFamily(fontFamily)
    }
    private val colorPattern = Regex("^#[0-9A-Fa-f]{6}$")

    fun normalizeFontFamily(fontFamily: String): String {
        val normalized = fontFamily.trim().lowercase(Locale.ROOT)
        return normalized.takeIf { it in allowedFonts } ?: "sans-serif"
    }

    fun normalizeSubtitleColor(color: String): String {
        val trimmed = color.trim()
        return trimmed.takeIf { colorPattern.matches(it) }?.uppercase(Locale.ROOT) ?: "#FFFFFF"
    }

    fun styleOptions(style: SubtitleStyle, playbackSpeed: Double): List<Pair<String, String>> {
        val font = mpvFontFamily(style.fontFamily)
        val color = normalizeSubtitleColor(style.color)
        return listOf(
            "sub-font-size" to style.fontSize.coerceIn(30, 80).toString(),
            "sub-font" to font,
            "sub-color" to color,
            "sub-border-size" to String.format(Locale.US, "%.1f", style.outlineSize.coerceIn(0.0, 8.0)),
            "sub-pos" to style.position.coerceIn(10, 100).toString(),
            "sub-bold" to if (style.bold) "yes" else "no",
            "sub-italic" to if (style.italic) "yes" else "no",
            "sub-ass-override" to "force",
            "speed" to String.format(Locale.US, "%.2f", playbackSpeed.coerceIn(0.25, 3.0)),
        )
    }

    /**
     * Builds the `loadfile` options argument for options that must not be global
     * (credentials/proxy headers). Values use mpv's percent-length syntax so the
     * key/value list parser passes them through unchanged.
     */
    fun loadfileOptions(options: MpvOptions): String? {
        val parts = buildList {
            options.httpHeaderFields?.let { add("http-header-fields=${percentPrefix(it)}") }
            options.userAgent?.let { add("user-agent=${percentPrefix(it)}") }
        }
        return parts.joinToString(",").ifEmpty { null }
    }

    fun isSupportedUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isISOControl() || it.isWhitespace() }) return false
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun subtitleCommands(
        subtitles: List<SubtitleOption>,
        preferredLanguage: String,
    ): List<SubtitleCommand> {
        val seenUrls = mutableSetOf<String>()
        val candidates = subtitles.mapNotNull { option ->
            val url = option.subtitle.url.trim()
            if (!isSupportedUrl(url) || !seenUrls.add(url)) return@mapNotNull null

            val lang = option.subtitle.lang.trim().ifBlank { "und" }
            val label = option.subtitle.label?.trim()?.takeIf { it.isNotEmpty() } ?: lang
            SubtitleCommand(url, flags = "auto", label = cleanText(label), lang = cleanText(lang))
        }

        val selectedIndex = candidates.indexOfFirst { matchesLanguage(it.lang, preferredLanguage) }
        val selected = if (selectedIndex >= 0) selectedIndex else if (candidates.isNotEmpty()) 0 else -1
        val limited = when {
            candidates.size <= MAX_SUBTITLE_TRACKS -> candidates
            selected !in 0 until MAX_SUBTITLE_TRACKS ->
                candidates.take(MAX_SUBTITLE_TRACKS - 1) + candidates[selected]
            else -> candidates.take(MAX_SUBTITLE_TRACKS)
        }
        return limited.map { command ->
            if (command == candidates[selected]) command.copy(flags = "select") else command
        }
    }

    fun withoutSelectionFlags(commands: List<SubtitleCommand>): List<SubtitleCommand> =
        commands.map { command ->
            if (command.flags == "select") command.copy(flags = "auto") else command
        }

    fun slangOption(preferredLanguage: String): String? {
        val normalized = preferredLanguage.trim().lowercase(Locale.ROOT).replace('_', '-')
        if (normalized.isEmpty()) return null
        val primary = normalized.substringBefore('-')
        val family = languageFamily(primary)
        val codes = languageCodesByFamily[family] ?: listOf(normalized)
        return codes.joinToString(",")
    }

    fun secondsOptionValue(milliseconds: Long): String =
        String.format(Locale.US, "%.3f", milliseconds.coerceAtLeast(0L) / 1000.0)

    fun forcedOptions(caBundlePath: String): List<Pair<String, String>> = listOf(
        "tls-ca-file" to caBundlePath,
        "tls-verify" to "yes",
        "force-window" to "no",
    )

    fun tlsCaFile(filesDir: File): String =
        File(filesDir, "cacert.pem").absolutePath

    fun ensureBundledFont(openAsset: () -> InputStream?, targetFile: File): Boolean =
        ensureCaBundle(openAsset, targetFile)

    fun ensureCaBundle(openAsset: () -> InputStream?, targetFile: File): Boolean {
        return try {
            val input = openAsset() ?: return false
            input.use { stream ->
                val expectedSize = stream.available().toLong()
                if (expectedSize > 0L && targetFile.isFile && targetFile.length() == expectedSize) {
                    return true
                }
                targetFile.parentFile?.mkdirs()
                val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                tempFile.outputStream().use { output -> stream.copyTo(output) }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile.isFile && targetFile.length() > 0L
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun matchesLanguage(trackLang: String, preferredLanguage: String): Boolean {
        val preferred = preferredLanguage.trim().lowercase(Locale.ROOT).replace('_', '-')
        if (preferred.isEmpty()) return false
        val track = trackLang.trim().lowercase(Locale.ROOT).replace('_', '-')
        if (track.isEmpty()) return false
        if (track == preferred) return true

        val preferredFamily = languageFamily(preferred)
        return languageFamily(track) == preferredFamily
    }

    private fun languageFamily(language: String): String {
        val normalized = language.substringBefore('-')
        return languageAliasToFamily[normalized] ?: normalized
    }

    private val languageCodesByFamily: Map<String, List<String>> = mapOf(
        "vie" to listOf("vie", "vi"),
        "eng" to listOf("eng", "en"),
        "jpn" to listOf("jpn", "ja"),
        "kor" to listOf("kor", "ko"),
        "zho" to listOf("chi", "zho", "zh"),
        "fra" to listOf("fra", "fre", "fr"),
        "spa" to listOf("spa", "es"),
        "por" to listOf("por", "pt"),
        "deu" to listOf("deu", "ger", "de"),
        "rus" to listOf("rus", "ru"),
        "ara" to listOf("ara", "ar"),
        "tha" to listOf("tha", "th"),
        "ind" to listOf("ind", "id"),
    )

    private val languageAliasToFamily: Map<String, String> = buildMap {
        for ((family, codes) in languageCodesByFamily) {
            for (code in codes) put(code, family)
        }
    }

    private fun percentPrefix(value: String): String =
        "%${value.toByteArray(Charsets.UTF_8).size}%$value"

    private fun cleanText(value: String): String =
        value.replace(Regex("[\\r\\n\\u0000]"), " ").trim().ifEmpty { "und" }
}
