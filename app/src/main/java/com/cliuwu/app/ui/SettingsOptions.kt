package com.cliuwu.app.ui

data class SubtitleLanguageOption(
    val code: String,
    val label: String,
)

object SettingsOptions {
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
}
