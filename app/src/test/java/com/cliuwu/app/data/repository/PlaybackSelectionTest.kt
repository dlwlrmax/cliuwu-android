package com.cliuwu.app.data.repository

import com.cliuwu.app.data.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSelectionTest {

    @Test
    fun nextEpisodesAfterReturnsRemainingEpisodesInOrder() {
        val episodes = listOf(
            Episode(number = 1, title = "One", duration = "", season = 1, videoId = "tt1:1:1"),
            Episode(number = 2, title = "Two", duration = "", season = 1, videoId = "tt1:1:2"),
            Episode(number = 3, title = "Three", duration = "", season = 1, videoId = "tt1:1:3"),
        )

        val next = nextEpisodesAfter(episodes, currentVideoId = "tt1:1:1")

        assertEquals(
            listOf(
                PlaybackEpisode(videoId = "tt1:1:2", label = "S1 E2"),
                PlaybackEpisode(videoId = "tt1:1:3", label = "S1 E3"),
            ),
            next,
        )
        assertTrue(nextEpisodesAfter(episodes, currentVideoId = "tt1:1:3").isEmpty())
    }
}
