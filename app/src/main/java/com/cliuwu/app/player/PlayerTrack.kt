package com.cliuwu.app.player

import `is`.xyz.mpv.MPVNode
import java.util.Locale
import kotlin.math.roundToInt

data class PlayerTrack(
    val id: Int,
    val title: String,
    val language: String,
    val forced: Boolean = false,
    val isDefault: Boolean = false,
    val external: Boolean = false,
    val codec: String = "",
) {
    val displayLabel: String
        get() {
            val base = title.trim().ifEmpty { languageName(language) }.ifEmpty { "Track $id" }
            val parts = mutableListOf(base)
            if (title.isNotBlank()) {
                val languageLabel = languageName(language)
                if (languageLabel.isNotEmpty() && !languageLabel.equals(base, ignoreCase = true)) {
                    parts += languageLabel
                }
            }
            if (forced) parts += "forced"
            if (isDefault) parts += "default"
            if (external) parts += "external"
            codec.trim().takeIf { it.isNotEmpty() }?.let { parts += it }
            return parts.joinToString(" · ")
        }
}

private val LANGUAGE_NAMES = mapOf(
    "eng" to "English", "en" to "English",
    "vie" to "Vietnamese", "vi" to "Vietnamese",
    "jpn" to "Japanese", "ja" to "Japanese",
    "kor" to "Korean", "ko" to "Korean",
    "zho" to "Chinese", "chi" to "Chinese", "zh" to "Chinese",
    "fra" to "French", "fre" to "French", "fr" to "French",
    "spa" to "Spanish", "es" to "Spanish",
    "por" to "Portuguese", "pt" to "Portuguese",
    "deu" to "German", "ger" to "German", "de" to "German",
    "rus" to "Russian", "ru" to "Russian",
    "ara" to "Arabic", "ar" to "Arabic",
    "tha" to "Thai", "th" to "Thai",
    "ind" to "Indonesian", "id" to "Indonesian",
)

private fun languageName(language: String): String {
    val normalized = language.trim().lowercase(Locale.ROOT).substringBefore('-')
    if (normalized.isEmpty()) return ""
    return LANGUAGE_NAMES[normalized] ?: language.trim()
}

data class PlayerTrackSnapshot(
    val audioTracks: List<PlayerTrack> = emptyList(),
    val subtitleTracks: List<PlayerTrack> = emptyList(),
    val selectedAudioId: Int? = null,
    val selectedSubtitleId: Int? = null,
)

object PlayerTrackParser {
    fun parse(root: MPVNode?): PlayerTrackSnapshot {
        val entries = root?.asArray() ?: return PlayerTrackSnapshot()
        val audio = mutableListOf<PlayerTrack>()
        val subtitles = mutableListOf<PlayerTrack>()
        var selectedAudioId: Int? = null
        var selectedSubtitleId: Int? = null

        for (entry in entries) {
            val id = entry["id"]?.asInt()?.toInt() ?: continue
            val title = entry["title"]?.asString().orEmpty()
            val language = entry["lang"]?.asString().orEmpty()
            val selected = entry["selected"]?.asBoolean() == true
            val track = PlayerTrack(
                id = id,
                title = title,
                language = language,
                forced = entry["forced"]?.asBoolean() == true,
                isDefault = entry["default"]?.asBoolean() == true,
                external = entry["external"]?.asBoolean() == true,
                codec = entry["codec"]?.asString().orEmpty(),
            )
            when (entry["type"]?.asString()) {
                "audio" -> {
                    audio += track
                    if (selected) selectedAudioId = id
                }
                "sub" -> {
                    subtitles += track
                    if (selected) selectedSubtitleId = id
                }
            }
        }
        return PlayerTrackSnapshot(
            audioTracks = audio,
            subtitleTracks = subtitles,
            selectedAudioId = selectedAudioId,
            selectedSubtitleId = selectedSubtitleId,
        )
    }
}

fun formatSpeed(speed: Double): String {
    val clamped = speed.takeIf { it.isFinite() }?.coerceAtLeast(0.25) ?: 1.0
    val hundredths = (clamped * 100.0).roundToInt()
    val whole = hundredths / 100
    val fraction = hundredths % 100
    val text = when {
        fraction == 0 -> "$whole.0"
        fraction % 10 == 0 -> "$whole.${fraction / 10}"
        else -> "$whole.${fraction.toString().padStart(2, '0')}"
    }
    return "$text×"
}
