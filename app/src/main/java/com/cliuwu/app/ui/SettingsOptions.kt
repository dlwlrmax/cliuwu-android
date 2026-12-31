package com.cliuwu.app.ui

data class SubtitleLanguageOption(
    val code: String,
    val label: String,
)

data class SettingsChoice(
    val value: String,
    val label: String,
)

object SettingsOptions {
    val subtitleFonts: List<SettingsChoice> = listOf(
        SettingsChoice("sans-serif", "Mặc định"),
        SettingsChoice("sans-serif-condensed", "Hẹp (Condensed)"),
        SettingsChoice("serif", "Serif"),
        SettingsChoice("serif-monospace", "Typewriter"),
        SettingsChoice("monospace", "Monospace"),
        SettingsChoice("cursive", "Viết tay"),
        SettingsChoice("casual", "Casual"),
        SettingsChoice("sans-serif-smallcaps", "Small Caps"),
        SettingsChoice("itim", "Itim"),
    )

    val subtitleColors: List<SettingsChoice> = listOf(
        SettingsChoice("#FFFFFF", "Trắng"),
        SettingsChoice("#FFFF66", "Vàng"),
        SettingsChoice("#80D8FF", "Xanh nhạt"),
        SettingsChoice("#B9F6CA", "Xanh lá"),
        SettingsChoice("#FFB3C7", "Hồng"),
    )

    val playbackSpeeds: List<Double> = listOf(0.75, 1.0, 1.25, 1.5, 2.0)

    val subtitleLanguages: List<SubtitleLanguageOption> = listOf(
        SubtitleLanguageOption("vie", "Tiếng Việt"),
        SubtitleLanguageOption("eng", "English"),
        SubtitleLanguageOption("jpn", "日本語"),
        SubtitleLanguageOption("kor", "한국어"),
        SubtitleLanguageOption("zho", "中文"),
        SubtitleLanguageOption("fra", "Français"),
        SubtitleLanguageOption("spa", "Español"),
        SubtitleLanguageOption("por", "Português"),
        SubtitleLanguageOption("deu", "Deutsch"),
        SubtitleLanguageOption("rus", "Русский"),
        SubtitleLanguageOption("ara", "العربية"),
        SubtitleLanguageOption("tha", "ไทย"),
        SubtitleLanguageOption("ind", "Bahasa Indonesia"),
    )

    fun labelFor(code: String): String {
        val trimmed = code.trim()
        return subtitleLanguages.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.label
            ?: trimmed
    }

    /**
     * mpv `sub-pos=100` anchors subtitles at the bottom and lower values move them
     * upward; convert that to a monotonically increasing preview top inset in dp.
     */
    fun subtitlePreviewTopInsetDp(position: Int): Float =
        ((position.coerceIn(10, 100) - 10) / 90f) * 100f

    fun subtitlePreviewColorArgb(hex: String): Long {
        val trimmed = hex.trim()
        val raw = if (trimmed.startsWith("#")) trimmed.substring(1) else trimmed
        if (raw.length != 6 || !raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return 0xFFFFFFFF
        }
        return 0xFF000000L or raw.toLong(16)
    }
}
