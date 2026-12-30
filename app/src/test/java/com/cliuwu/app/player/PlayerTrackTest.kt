package com.cliuwu.app.player

import `is`.xyz.mpv.MPVNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerTrackTest {
    @Test
    fun parsesAudioAndSubtitleTracksWithSelection() {
        val root = MPVNode.ArrayNode(
            arrayOf(
                track(id = 1, type = "video", selected = true),
                track(id = 2, type = "audio", title = "English", lang = "eng", selected = true),
                track(id = 3, type = "audio", lang = "jpn"),
                track(id = 4, type = "sub", title = "Tiếng Việt", lang = "vi", selected = true),
                track(id = 5, type = "sub", title = "English", lang = "en"),
                track(id = 6, type = "unknown"),
            ),
        )

        val parsed = PlayerTrackParser.parse(root)

        assertEquals(listOf(2, 3), parsed.audioTracks.map { it.id })
        assertEquals(listOf(4, 5), parsed.subtitleTracks.map { it.id })
        assertEquals(2, parsed.selectedAudioId)
        assertEquals(4, parsed.selectedSubtitleId)
        assertEquals("English", parsed.audioTracks.first().displayLabel)
        assertEquals("Japanese", parsed.audioTracks[1].displayLabel)
        assertEquals("Tiếng Việt · Vietnamese", parsed.subtitleTracks.first().displayLabel)
    }

    @Test
    fun labelsIncludeLanguageAndFlagsForDuplicateTracks() {
        val root = MPVNode.ArrayNode(
            arrayOf(
                track(id = 2, type = "audio", title = "English", lang = "eng", forced = true, isDefault = true, codec = "ac3"),
                track(id = 3, type = "sub", lang = "jpn"),
                track(id = 4, type = "sub", title = "Tiếng Việt", lang = "vi", forced = true, codec = "subrip"),
            ),
        )

        val parsed = PlayerTrackParser.parse(root)

        assertEquals("English · forced · default · ac3", parsed.audioTracks.single().displayLabel)
        assertEquals("Japanese", parsed.subtitleTracks[0].displayLabel)
        assertEquals("Tiếng Việt · Vietnamese · forced · subrip", parsed.subtitleTracks[1].displayLabel)
    }

    @Test
    fun handlesMissingOrDisabledSelection() {
        val root = MPVNode.ArrayNode(
            arrayOf(
                track(id = 3, type = "audio", title = " ", lang = "", selected = false),
                track(id = 4, type = "sub", selected = false),
            ),
        )

        val parsed = PlayerTrackParser.parse(root)

        assertEquals("Track 3", parsed.audioTracks.single().displayLabel)
        assertNull(parsed.selectedSubtitleId)
        assertEquals(listOf(4), parsed.subtitleTracks.map { it.id })
    }

    @Test
    fun handlesNullAndMalformedNodes() {
        val empty = PlayerTrackParser.parse(null)
        assertTrue(empty.audioTracks.isEmpty())
        assertTrue(empty.subtitleTracks.isEmpty())
        assertNull(empty.selectedSubtitleId)

        val malformed = PlayerTrackParser.parse(
            MPVNode.ArrayNode(
                arrayOf(
                    MPVNode.StringNode("not a map"),
                    MPVNode.MapNode(mapOf("type" to MPVNode.StringNode("audio"))),
                    MPVNode.MapNode(
                        mapOf(
                            "id" to MPVNode.IntNode(7),
                            "type" to MPVNode.StringNode("sub"),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(listOf(7), malformed.subtitleTracks.map { it.id })
        assertTrue(malformed.audioTracks.isEmpty())
    }

    @Test
    fun formatsPlaybackSpeedForControls() {
        assertEquals("0.5×", formatSpeed(0.5))
        assertEquals("0.75×", formatSpeed(0.75))
        assertEquals("1.0×", formatSpeed(1.0))
        assertEquals("1.25×", formatSpeed(1.25))
        assertEquals("1.5×", formatSpeed(1.5))
        assertEquals("2.0×", formatSpeed(2.0))
    }

    private fun track(
        id: Int,
        type: String,
        title: String = "",
        lang: String = "",
        selected: Boolean = false,
        forced: Boolean = false,
        isDefault: Boolean = false,
        codec: String = "",
    ): MPVNode = MPVNode.MapNode(
        mapOf(
            "id" to MPVNode.IntNode(id.toLong()),
            "type" to MPVNode.StringNode(type),
            "title" to MPVNode.StringNode(title),
            "lang" to MPVNode.StringNode(lang),
            "selected" to MPVNode.BooleanNode(selected),
            "forced" to MPVNode.BooleanNode(forced),
            "default" to MPVNode.BooleanNode(isDefault),
            "codec" to MPVNode.StringNode(codec),
        ),
    )
}
