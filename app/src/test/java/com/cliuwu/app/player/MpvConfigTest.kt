package com.cliuwu.app.player

import com.cliuwu.app.data.addon.Subtitle
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import com.cliuwu.app.data.repository.SubtitleOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MpvConfigTest {

    @Test
    fun optionsExtractsUserAgentAndFormatsHeadersForMpv() {
        val options = MpvConfig.options(
            headers = linkedMapOf(
                "Authorization" to "Bearer token",
                "User-Agent" to "Cliuwu Player/1.0",
                "Accept" to "video/*, application/octet-stream",
                "Bad Header" to "ignored",
                "X-Injected" to "value\r\nX-Evil: 1",
                "X-Empty" to "  ",
            ),
            resumePositionMs = 120_000L,
        )

        assertEquals("Cliuwu Player/1.0", options.userAgent)
        assertEquals(
            "Authorization: Bearer token,Accept: video/*\\, application/octet-stream",
            options.httpHeaderFields,
        )
        assertEquals(120.0, options.startSeconds!!, 0.001)
    }

    @Test
    fun optionsWithoutHeadersOrResumeAreNull() {
        val options = MpvConfig.options(emptyMap(), resumePositionMs = 4_999L)

        assertNull(options.userAgent)
        assertNull(options.httpHeaderFields)
        assertNull(options.startSeconds)
        assertNull(MpvConfig.loadfileOptions(options))
    }

    @Test
    fun optionsEscapeBackslashesAndCommasInHeaderValues() {
        val options = MpvConfig.options(
            headers = linkedMapOf(
                "X-Path" to "C:\\temp\\a,b\\",
                "Accept" to "*/*",
            ),
            resumePositionMs = 0L,
        )

        assertEquals(
            "X-Path: C:\\\\temp\\\\a\\,b\\\\,Accept: */*",
            options.httpHeaderFields,
        )
    }

    @Test
    fun loadfileOptionsUsePercentLengthValuesForFileLocalHeaders() {
        val options = MpvConfig.options(
            headers = linkedMapOf(
                "Authorization" to "Bearer token",
                "User-Agent" to "Cliuwu Player/1.0",
            ),
            resumePositionMs = 120_000L,
        )

        assertEquals(
            "http-header-fields=%27%Authorization: Bearer token,user-agent=%17%Cliuwu Player/1.0",
            MpvConfig.loadfileOptions(options),
        )
    }

    @Test
    fun subtitleCommandsSelectPreferredLanguageAliasAndMarkRestAuto() {
        val subtitles = listOf(
            SubtitleOption("Sub", Subtitle(url = "https://sub/eng.srt", lang = "eng", label = "English")),
            SubtitleOption("Sub", Subtitle(url = "https://sub/vi.srt", lang = "vi-VN", label = "Tiếng Việt")),
            SubtitleOption("Sub", Subtitle(url = "https://sub/vi.srt", lang = "vie", label = "Duplicate")),
            SubtitleOption("Sub", Subtitle(url = "https://sub/und.srt", lang = "und", label = null)),
        )

        val commands = MpvConfig.subtitleCommands(subtitles, preferredLanguage = "vie")

        assertEquals(3, commands.size)
        assertEquals(
            SubtitleCommand("https://sub/eng.srt", "auto", "English", "eng"),
            commands[0],
        )
        assertEquals(
            SubtitleCommand("https://sub/vi.srt", "select", "Tiếng Việt", "vi-VN"),
            commands[1],
        )
        assertEquals(
            SubtitleCommand("https://sub/und.srt", "auto", "und", "und"),
            commands[2],
        )
        assertEquals(
            listOf("sub-add", "https://sub/vi.srt", "select", "Tiếng Việt", "vi-VN"),
            commands[1].toMpvArgs(),
        )
    }

    @Test
    fun subtitleCommandsCapTracksAndKeepPreferredSelection() {
        val subtitles = (0 until 30).map { index ->
            val lang = if (index == 20) "vie" else "eng"
            SubtitleOption(
                "Sub",
                Subtitle(url = "https://sub/$index.srt", lang = lang, label = "Track $index"),
            )
        }

        val commands = MpvConfig.subtitleCommands(subtitles, preferredLanguage = "vie")

        assertEquals(MpvConfig.MAX_SUBTITLE_TRACKS, commands.size)
        val selected = commands.single { it.flags == "select" }
        assertEquals("https://sub/20.srt", selected.url)
    }

    @Test
    fun subtitleCommandsSelectFirstTrackWhenPreferredLanguageMissing() {
        val subtitles = listOf(
            SubtitleOption("Sub", Subtitle(url = "https://sub/eng.srt", lang = "eng", label = "English")),
            SubtitleOption("Sub", Subtitle(url = "https://sub/jpn.srt", lang = "jpn", label = "日本語")),
        )

        val commands = MpvConfig.subtitleCommands(subtitles, preferredLanguage = "vie")

        assertEquals("select", commands[0].flags)
        assertEquals("auto", commands[1].flags)
    }

    @Test
    fun subtitleCommandsIgnoreBlankAndNonHttpUrls() {
        val commands = MpvConfig.subtitleCommands(
            listOf(
                SubtitleOption("Sub", Subtitle(url = "  ", lang = "vie")),
                SubtitleOption("Sub", Subtitle(url = "file:///sdcard/x.srt", lang = "vie")),
                SubtitleOption("Sub", Subtitle(url = "data:text/plain,hi", lang = "vie")),
                SubtitleOption("Sub", Subtitle(url = "https://sub/ok.srt", lang = "vie")),
            ),
            preferredLanguage = "vie",
        )

        assertEquals(1, commands.size)
        assertEquals("https://sub/ok.srt", commands.single().url)
    }

    @Test
    fun subtitleCommandsMatchExpandedLanguageAliases() {
        val commands = MpvConfig.subtitleCommands(
            listOf(
                SubtitleOption("Sub", Subtitle(url = "https://sub/en.srt", lang = "eng")),
                SubtitleOption("Sub", Subtitle(url = "https://sub/pt.srt", lang = "por")),
            ),
            preferredLanguage = "pt-BR",
        )

        assertEquals("select", commands[1].flags)
        assertEquals("por", commands[1].lang)
    }

    @Test
    fun caBundleCopiesPackagedAssetAndRejectsMissingAsset() {
        val dir = Files.createTempDirectory("cliuwu-ca").toFile()
        try {
            val target = File(dir, "cacert.pem")
            val data = ("-----BEGIN CERTIFICATE-----\n" + "A".repeat(200)).toByteArray()
            assertTrue(MpvConfig.ensureCaBundle({ ByteArrayInputStream(data) }, target))
            assertEquals(data.size.toLong(), target.length())
            assertEquals(String(data), target.readText())

            val missingTarget = File(dir, "missing.pem")
            assertFalse(MpvConfig.ensureCaBundle({ null }, missingTarget))
            assertFalse(missingTarget.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun resumePolicyStartsOnlyAfterMinimumWatchingThreshold() {
        assertNull(PlaybackResume.startSeconds(0L))
        assertNull(PlaybackResume.startSeconds(9_999L))
        assertEquals(10.0, PlaybackResume.startSeconds(10_000L)!!, 0.001)
        assertEquals(125.5, PlaybackResume.startSeconds(125_500L)!!, 0.001)
    }

    @Test
    fun resumePolicySavesMeaningfulPositionAndAvoidsNearEnd() {
        assertTrue(PlaybackResume.shouldSave(positionMs = 6_000L, durationMs = 600_000L))
        assertTrue(PlaybackResume.shouldSave(positionMs = 6_000L, durationMs = 0L))
        assertFalse(PlaybackResume.shouldSave(positionMs = 4_000L, durationMs = 600_000L))
        assertFalse(PlaybackResume.shouldSave(positionMs = 575_000L, durationMs = 600_000L))
        assertFalse(PlaybackResume.shouldSave(positionMs = 600_000L, durationMs = 600_000L))
        assertTrue(PlaybackResume.shouldClear(positionMs = 575_000L, durationMs = 600_000L))
        assertTrue(PlaybackResume.shouldClear(positionMs = 600_000L, durationMs = 600_000L))
        assertFalse(PlaybackResume.shouldClear(positionMs = 100_000L, durationMs = 600_000L))
        assertFalse(PlaybackResume.shouldClear(positionMs = 600_000L, durationMs = 0L))
    }

    @Test
    fun startSecondsStringUsesLocaleIndependentDecimal() {
        assertEquals("125.500", MpvConfig.secondsOptionValue(125_500L))
    }

    @Test
    fun resumePositionKeyIsScopedByVideoId() {
        assertEquals("resume_ms:tt123:1:2", PlaybackResume.positionKey("tt123:1:2"))
    }

    @Test
    fun acceptsOnlyHttpAndHttpsUrls() {
        assertTrue(MpvConfig.isSupportedUrl("https://stream.test/video.mkv"))
        assertTrue(MpvConfig.isSupportedUrl(" http://localhost:8080/video.mp4 "))
        assertFalse(MpvConfig.isSupportedUrl("ftp://stream.test/video.mkv"))
        assertFalse(MpvConfig.isSupportedUrl("file:///sdcard/video.mkv"))
        assertFalse(MpvConfig.isSupportedUrl("javascript:alert(1)"))
        assertFalse(MpvConfig.isSupportedUrl(""))
    }

    @Test
    fun mapsPreferredLanguageToMpvSlangList() {
        assertEquals("vie,vi", MpvConfig.slangOption("vie"))
        assertEquals("vie,vi", MpvConfig.slangOption("vi-VN"))
        assertEquals("eng,en", MpvConfig.slangOption("eng"))
        assertEquals("jpn,ja", MpvConfig.slangOption("ja"))
        assertEquals("por,pt", MpvConfig.slangOption("POR"))
        assertEquals("por,pt", MpvConfig.slangOption("pt-BR"))
        assertEquals("deu,ger,de", MpvConfig.slangOption("ger"))
        assertEquals("rus,ru", MpvConfig.slangOption("ru"))
        assertEquals("ara,ar", MpvConfig.slangOption("ar"))
        assertNull(MpvConfig.slangOption("  "))
    }

    @Test
    fun forcedOptionsKeepTlsVerificationAndWindowGuard() {
        val forced = MpvConfig.forcedOptions("/data/ca.pem").toMap()

        assertEquals("/data/ca.pem", forced["tls-ca-file"])
        assertEquals("yes", forced["tls-verify"])
        assertEquals("no", forced["force-window"])
    }

    @Test
    fun withoutSelectionFlagsDemotesPreferredTrackBeforeApplying() {
        val commands = listOf(
            SubtitleCommand("https://sub/a.srt", flags = "select", label = "A", lang = "eng"),
            SubtitleCommand("https://sub/b.srt", flags = "auto", label = "B", lang = "vie"),
        )

        val demoted = MpvConfig.withoutSelectionFlags(commands)

        assertEquals(listOf("auto", "auto"), demoted.map { it.flags })
        assertEquals(listOf("https://sub/a.srt", "https://sub/b.srt"), demoted.map { it.url })
    }
}

// Phase: settings for subtitle appearance and default playback speed
class MpvConfigStyleTest {
    @org.junit.Test
    fun styleOptionsClampAndFormatSubtitleAppearance() {
        val style = SubtitleStyle(
            fontSize = 200,
            fontFamily = "comic",
            color = "bad",
            outlineSize = 99.0,
            position = 150,
            bold = true,
            italic = false,
        )
        org.junit.Assert.assertEquals(
            listOf(
                "sub-font-size" to "80",
                "sub-font" to "sans-serif",
                "sub-color" to "#FFFFFF",
                "sub-border-size" to "8.0",
                "sub-pos" to "100",
                "sub-bold" to "yes",
                "sub-italic" to "no",
                "sub-ass-override" to "force",
                "speed" to "3.00",
            ),
            MpvConfig.styleOptions(style, 99.0),
        )
    }

    @org.junit.Test
    fun mapsExtraSubtitleFontsToSystemMpvFamilies() {
        org.junit.Assert.assertEquals("Roboto Condensed", MpvConfig.mpvFontFamily("sans-serif-condensed"))
        org.junit.Assert.assertEquals("Cutive Mono", MpvConfig.mpvFontFamily("serif-monospace"))
        org.junit.Assert.assertEquals("Dancing Script", MpvConfig.mpvFontFamily("cursive"))
        org.junit.Assert.assertEquals("Coming Soon", MpvConfig.mpvFontFamily("casual"))
        org.junit.Assert.assertEquals("Carrois Gothic SC", MpvConfig.mpvFontFamily("sans-serif-smallcaps"))
        org.junit.Assert.assertEquals("Itim", MpvConfig.mpvFontFamily("itim"))
        org.junit.Assert.assertEquals(
            java.io.File("/tmp/files/mpv/fonts"),
            MpvConfig.bundledFontsDir(java.io.File("/tmp/files")),
        )
        org.junit.Assert.assertEquals("sans-serif", MpvConfig.mpvFontFamily("unknown"))
        val style = SubtitleStyle(fontFamily = "cursive")
        org.junit.Assert.assertTrue(
            MpvConfig.styleOptions(style, 1.0).contains("sub-font" to "Dancing Script"),
        )
    }

    @org.junit.Test
    fun hardwareDecodingOptionCarriesThroughToMpvOptions() {
        val defaults = MpvConfig.options(emptyMap(), 0L)
        org.junit.Assert.assertTrue(defaults.hardwareDecoding)
        val software = MpvConfig.options(emptyMap(), 0L, hardwareDecoding = false)
        org.junit.Assert.assertFalse(software.hardwareDecoding)
    }

    @org.junit.Test
    fun normalizesInvalidFontAndColorValues() {
        org.junit.Assert.assertEquals("sans-serif", MpvConfig.normalizeFontFamily("comic"))
        org.junit.Assert.assertEquals("serif", MpvConfig.normalizeFontFamily(" Serif "))
        org.junit.Assert.assertEquals("#FFFFFF", MpvConfig.normalizeSubtitleColor("bad"))
        org.junit.Assert.assertEquals("#AABBCC", MpvConfig.normalizeSubtitleColor(" #aabbcc "))
    }

    @org.junit.Test
    fun optionsCarrySubtitleStyleAndPlaybackSpeed() {
        val style = SubtitleStyle(fontSize = 64, color = "#FFFF00", outlineSize = 4.0, position = 80)
        val options = MpvConfig.options(
            headers = emptyMap(),
            resumePositionMs = 0L,
            subtitleStyle = style,
            playbackSpeed = 1.5,
        )
        org.junit.Assert.assertEquals(style, options.subtitleStyle)
        org.junit.Assert.assertEquals(1.5, options.playbackSpeed, 0.0001)
        org.junit.Assert.assertEquals(
            listOf("sub-font-size" to "64", "sub-color" to "#FFFF00", "speed" to "1.50"),
            MpvConfig.styleOptions(options.subtitleStyle, options.playbackSpeed)
                .filter { it.first == "sub-font-size" || it.first == "sub-color" || it.first == "speed" },
        )
    }
}
