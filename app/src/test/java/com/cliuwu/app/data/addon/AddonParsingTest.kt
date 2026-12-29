package com.cliuwu.app.data.addon

import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonParsingTest {

    private val json = AddonJson.instance

    @Test
    fun parsesManifestWithMixedResourcesAndCatalogs() {
        val manifest = json.decodeFromString<AddonManifest>(TestFixtures.read("manifest.json"))

        assertEquals("org.cliuwu.test", manifest.id)
        assertEquals("Test Addon", manifest.name)
        assertEquals(listOf("movie", "series"), manifest.types)
        assertEquals(4, manifest.resources.size)

        val catalog = manifest.resources[0]
        assertEquals("catalog", catalog.name)
        assertNull(catalog.types)
        assertNull(catalog.idPrefixes)

        val stream = manifest.resources[1]
        assertEquals("stream", stream.name)
        assertEquals(listOf("movie", "series"), stream.types)
        assertEquals(listOf("tt", "tb"), stream.idPrefixes)

        assertEquals(1, manifest.catalogs.size)
        val metaCatalog = manifest.catalogs.single()
        assertEquals("Top Movies", metaCatalog.displayName())
        assertEquals(listOf("search", "genre", "skip"), metaCatalog.extra.map { it.name })
        assertEquals(listOf("Action", "Drama"), metaCatalog.extra[1].options)
        assertFalse(manifest.behaviorHints.adult)
        assertEquals("https://example.com/bg.jpg", manifest.background)
    }

    @Test
    fun manifestRoundTripsThroughStoredJson() {
        val manifest = json.decodeFromString<AddonManifest>(TestFixtures.read("manifest.json"))
        val encoded = json.encodeToString(AddonManifest.serializer(), manifest)
        val decoded = json.decodeFromString<AddonManifest>(AddonManifest.serializer(), encoded)

        assertEquals(manifest, decoded)
    }

    @Test
    fun manifestResourceToleratesNullLists() {
        val manifest = json.decodeFromString<AddonManifest>(
            """
            {
              "id": "org.cliuwu.null-lists",
              "name": "Null Lists",
              "types": ["movie"],
              "resources": [{"name": "stream", "types": null, "idPrefixes": null}],
              "catalogs": []
            }
            """.trimIndent(),
        )

        val resource = manifest.resources.single()
        assertEquals("stream", resource.name)
        assertNull(resource.types)
        assertNull(resource.idPrefixes)
    }

    @Test
    fun mergesHeadersCaseInsensitivelyWithProxyWinning() {
        val stream = json.decodeFromString<Stream>(
            """
            {
              "url": "https://example.com/stream.mkv",
              "headers": {"authorization": "Legacy", "X-Keep": "1"},
              "behaviorHints": {
                "proxyHeaders": {"request": {"Authorization": "Proxy"}}
              }
            }
            """.trimIndent(),
        )

        val headers = stream.requestHeaders()
        assertEquals("Proxy", headers["Authorization"])
        assertEquals("1", headers["X-Keep"])
        assertFalse(headers.containsKey("authorization"))
        assertEquals(1, headers.keys.count { it.equals("authorization", ignoreCase = true) })
    }

    @Test
    fun matchesResourcesTypesAndIdPrefixes() {
        val manifest = json.decodeFromString<AddonManifest>(TestFixtures.read("manifest.json"))

        assertTrue(manifest.supports("stream", "movie", "tt123"))
        assertTrue(manifest.supports("stream", "series", "tb123"))
        assertFalse(manifest.supports("stream", "movie", "xy123"))
        assertFalse(manifest.supports("stream", "tv", "tt123"))

        assertTrue(manifest.supports("meta", "series", "tt123"))
        assertFalse(manifest.supports("meta", "movie", "tt123"))

        assertTrue(manifest.supports("subtitles", "movie", "tt123"))
        assertFalse(manifest.supports("subtitles", "movie", "xy123"))
        assertFalse(manifest.supports("unknown", "movie", "tt123"))
    }

    @Test
    fun parsesCatalogWithFlexibleRatings() {
        val response = json.decodeFromString<CatalogResponse>(TestFixtures.read("catalog.json"))

        assertEquals(2, response.metas.size)
        val first = response.metas[0]
        assertEquals("tt1234567", first.id)
        assertEquals("movie", first.type)
        assertEquals("Đêm Sâu Không Đáy", first.name)
        assertEquals("https://example.com/poster.jpg", first.poster)
        assertEquals("8.4", first.imdbRating)
        assertEquals("7.9", response.metas[1].imdbRating)
        assertEquals(listOf("Sci-Fi", "Bí ẩn"), first.genres)
    }

    @Test
    fun parsesMetaWithVideosAndHints() {
        val response = json.decodeFromString<MetaResponse>(TestFixtures.read("meta.json"))
        val meta = checkNotNull(response.meta)

        assertEquals("tt1234567", meta.id)
        assertEquals("series", meta.type)
        assertEquals("2026-", meta.releaseInfo)
        assertEquals("8.4", meta.imdbRating)
        assertEquals(2, meta.videos.size)
        assertEquals("tt1234567:1:1", meta.videos[0].id)
        assertEquals(1, meta.videos[0].season)
        assertEquals(1, meta.videos[0].episode)
        assertEquals("48 min", meta.videos[0].runtime)
        assertEquals("tt1234567:1:1", meta.behaviorHints.defaultVideoId)
    }

    @Test
    fun parsesStreamsAndMergesTorBoxHeaders() {
        val response = json.decodeFromString<StreamResponse>(TestFixtures.read("streams.json"))
        assertEquals(3, response.streams.size)

        val torbox = response.streams[0]
        assertEquals("https://store.torbox.example/stream.mkv", torbox.playableUrl)
        assertEquals("Show.S01E01.1080p.mkv", torbox.behaviorHints.filename)
        assertEquals(4_200_000_000L, torbox.behaviorHints.videoSize)
        assertTrue(torbox.behaviorHints.notWebReady)
        assertEquals("torbox-1080p", torbox.behaviorHints.bingeGroup)
        assertEquals("Bearer token-123", torbox.requestHeaders()["Authorization"])
        assertEquals("cliuwu", torbox.requestHeaders()["User-Agent"])

        val torrent = response.streams[1]
        assertNull(torrent.playableUrl)
        assertEquals("abc123", torrent.infoHash)
        assertEquals(1, torrent.fileIdx)
        assertEquals(listOf("tracker:udp://tracker.example:80"), torrent.sources)

        val legacy = response.streams[2]
        assertEquals("Proxy", legacy.requestHeaders()["Authorization"])
        assertEquals("https://example.com", legacy.requestHeaders()["Referer"])
    }

    @Test
    fun parsesSubtitlesWithOptionalFields() {
        val response = json.decodeFromString<SubtitlesResponse>(TestFixtures.read("subtitles.json"))
        assertEquals(2, response.subtitles.size)
        assertEquals("Tiếng Việt", response.subtitles[0].label)
        assertNull(response.subtitles[1].id)
        assertNull(response.subtitles[1].label)
        assertEquals("eng", response.subtitles[1].lang)
    }
}
