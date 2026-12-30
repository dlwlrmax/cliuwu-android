package com.cliuwu.app.data.catalog

import com.cliuwu.app.data.addon.AddonJson
import com.cliuwu.app.data.addon.StreamResponse
import com.cliuwu.app.data.addon.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamOptionTest {

    @Test
    fun mapsFixtureStreamsToDisplayModel() {
        val streams = AddonJson.instance.decodeFromString<StreamResponse>(TestFixtures.read("streams.json")).streams
            .mapIndexed { index, stream -> stream.toOption("TorBox Addon", index) }

        val direct = streams[0]
        assertEquals("TorBox Addon", direct.addonName)
        assertEquals("1080p WEB-DL", direct.displayTitle)
        assertTrue(direct.displayDetail.contains("TorBox"))
        assertTrue(direct.displayDetail.contains("Show.S01E01.1080p.mkv"))
        assertEquals(1, Regex("4\\.2 GB").findAll(direct.displayDetail).count())
        assertTrue(direct.isPlayable)
        assertFalse(direct.isCached)
        assertTrue(direct.searchText.contains("1080p", ignoreCase = true))

        val torrent = streams[1]
        assertEquals("720p HDTV", torrent.displayTitle)
        assertTrue(torrent.displayDetail.contains("Cần debrid"))
        assertFalse(torrent.isPlayable)

        val legacy = streams[2]
        assertTrue(legacy.isPlayable)
        assertTrue(legacy.displayTitle.isNotBlank())
    }

    @Test
    fun cachedMarkerIsDetectedFromStreamText() {
        val cached = AddonJson.instance.decodeFromString<StreamResponse>(
            """{"streams":[{"name":"TorBox","description":"[Cached] 1080p","url":"https://example.com/a.mkv"}]}""",
        ).streams.single().toOption("Addon", 0)

        assertTrue(cached.isCached)
    }

    @Test
    fun cachedMarkersIncludeDebridTagsInstantAndStandaloneCached() {
        fun option(json: String) = AddonJson.instance.decodeFromString<StreamResponse>(
            """{"streams":[$json]}""",
        ).streams.single().toOption("Addon", 0)

        assertTrue(
            option("""{"name":"TorBox","description":"CACHED 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"name":"[TB+] 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"name":"[RD+] 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"name":"[PM+] 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"name":"[AD+] 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"name":"[DL+] 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertTrue(
            option("""{"description":"Instant 4K","url":"https://example.com/a.mkv"}""").isCached,
        )
    }

    @Test
    fun uncachedAndNotCachedAreNotDetectedAsCached() {
        fun option(json: String) = AddonJson.instance.decodeFromString<StreamResponse>(
            """{"streams":[$json]}""",
        ).streams.single().toOption("Addon", 0)

        assertFalse(
            option("""{"description":"uncached release","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertFalse(
            option("""{"description":"not cached 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
        assertFalse(
            option("""{"description":"Not Cached 1080p","url":"https://example.com/a.mkv"}""").isCached,
        )
    }
}
