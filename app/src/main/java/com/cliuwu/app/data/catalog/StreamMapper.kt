package com.cliuwu.app.data.catalog

import com.cliuwu.app.data.addon.Stream
import java.util.Locale

private val DEBRID_CACHED_MARKERS = listOf("[tb+]", "[rd+]", "[pm+]", "[ad+]", "[dl+]")

private val CACHED_WORD = Regex("""(?<!not )\bcached\b""")

private val INSTANT_WORD = Regex("""\binstant\b""")

data class StreamOption(
    val addonName: String,
    val stream: Stream,
    val index: Int,
) {
    val displayTitle: String by lazy {
        stream.title?.firstNonBlankLine()
            ?: stream.description?.firstNonBlankLine()
            ?: stream.name?.takeIf { it.isNotBlank() }?.trim()
            ?: "Stream ${index + 1}"
    }

    val displayDetail: String by lazy {
        val parts = LinkedHashSet<String>()
        stream.name?.trim()?.takeIf { it.isNotBlank() && it != displayTitle }?.let(parts::add)
        stream.description?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && it != displayTitle }
            ?.forEach(parts::add)
        stream.behaviorHints.filename?.takeIf { it.isNotBlank() }?.let(parts::add)
        stream.behaviorHints.videoSize?.takeIf { it > 0 }?.let { parts.add(formatBytes(it)) }
        if (stream.playableUrl == null && !stream.infoHash.isNullOrBlank()) {
            parts.add("Cần debrid")
        }
        if (parts.isEmpty()) {
            parts.add(if (isPlayable) "Phát trực tiếp" else "Không phát được")
        }
        parts.joinToString(" · ")
    }

    val isPlayable: Boolean get() = !stream.playableUrl.isNullOrBlank()

    val isCached: Boolean by lazy {
        listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.behaviorHints.filename,
            stream.behaviorHints.bingeGroup,
        ).any { text ->
            val lower = text.lowercase()
            DEBRID_CACHED_MARKERS.any { lower.contains(it) } ||
                CACHED_WORD.containsMatchIn(lower) ||
                INSTANT_WORD.containsMatchIn(lower)
        }
    }

    val searchText: String by lazy {
        listOfNotNull(
            displayTitle,
            displayDetail,
            stream.name,
            stream.title,
            stream.description,
            stream.behaviorHints.filename,
            stream.behaviorHints.bingeGroup,
        ).joinToString(" ")
    }
}

fun Stream.toOption(addonName: String, index: Int): StreamOption =
    StreamOption(addonName = addonName, stream = this, index = index)

private fun String.firstNonBlankLine(): String? =
    lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0)
    bytes >= 1_000 -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "$bytes B"
}
