package com.cliuwu.app.data.repository

import com.cliuwu.app.data.repository.StreamOptionSupport.streamOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextEpisodeSelectorTest {

    @Test
    fun prefersPlayableStreamWithMatchingBingeGroup() {
        val options = listOf(
            streamOption(url = null, bingeGroup = "group-a"),
            streamOption(url = "https://other.test/a.mkv", bingeGroup = "group-b"),
            streamOption(url = "https://same.test/a.mkv", bingeGroup = "group-a"),
        )

        val selected = NextEpisodeSelector.select(options, currentBingeGroup = "group-a")

        assertEquals("https://same.test/a.mkv", selected?.stream?.url)
    }

    @Test
    fun fallsBackToFirstPlayableWhenBingeGroupMissing() {
        val options = listOf(
            streamOption(url = null, bingeGroup = "group-a"),
            streamOption(url = "https://first.test/a.mkv", bingeGroup = "group-b"),
        )

        val selected = NextEpisodeSelector.select(options, currentBingeGroup = "group-a")

        assertEquals("https://first.test/a.mkv", selected?.stream?.url)
    }

    @Test
    fun returnsNullWhenNoPlayableStreams() {
        val options = listOf(streamOption(url = null, bingeGroup = "group-a"))

        assertNull(NextEpisodeSelector.select(options, currentBingeGroup = "group-a"))
    }
}
