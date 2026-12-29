package com.cliuwu.app.data.addon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class AddonUrlTest {

    @Test
    fun normalizesManifestSuffixAndTrailingSlashes() {
        assertEquals("https://example.com", AddonUrl.normalize("https://example.com/manifest.json"))
        assertEquals("https://example.com/addon", AddonUrl.normalize("https://example.com/addon/"))
        assertEquals("https://example.com/addon", AddonUrl.normalize("  https://example.com/addon/manifest.json  "))
    }

    @Test
    fun preservesHttpLocalhostAndPathPrefixes() {
        assertEquals("http://127.0.0.1:8080", AddonUrl.normalize("http://127.0.0.1:8080/manifest.json"))
        assertEquals(
            "https://torrentio.strem.fun/abc123",
            AddonUrl.normalize("https://torrentio.strem.fun/abc123/manifest.json"),
        )
    }

    @Test
    fun rejectsUnsupportedOrInvalidUrls() {
        listOf("ftp://example.com/manifest.json", "not a url", "https://", "file:///tmp/manifest.json")
            .forEach { raw ->
                assertThrows(AddonException.InvalidUrl::class.java) {
                    AddonUrl.normalize(raw)
                }
            }
    }

    @Test
    fun rejectsRemoteCleartextHttpButAllowsLocalHosts() {
        assertThrows(AddonException.InvalidUrl::class.java) {
            AddonUrl.normalize("http://example.com/manifest.json")
        }
        assertEquals("http://localhost:8080", AddonUrl.normalize("http://localhost:8080/manifest.json"))
        assertEquals("http://127.0.0.1:8080", AddonUrl.normalize("http://127.0.0.1:8080/manifest.json"))
        assertEquals("http://10.0.2.2:8080", AddonUrl.normalize("http://10.0.2.2:8080/manifest.json"))
    }

    @Test
    fun rejectsQueryAndFragmentWithoutLeakingInput() {
        listOf("https://example.com/addon?token=secret", "https://example.com/addon#frag").forEach { raw ->
            val error = assertThrows(AddonException.InvalidUrl::class.java) {
                AddonUrl.normalize(raw)
            }
            assertFalse(error.message.orEmpty().contains("secret"))
        }
    }

    @Test
    fun manifestUrlAlwaysPointsAtManifestJson() {
        assertEquals("https://example.com/addon/manifest.json", AddonUrl.manifestUrl("https://example.com/addon/"))
        assertEquals(
            "https://example.com/addon/manifest.json",
            AddonUrl.manifestUrl("https://example.com/addon/manifest.json"),
        )
    }

    @Test
    fun buildsResourceUrlBelowAddonPrefix() {
        assertEquals(
            "https://example.com/addon/meta/series/tt1234567.json",
            AddonUrl.resourceUrl("https://example.com/addon/", "meta", "series", "tt1234567"),
        )
    }

    @Test
    fun buildsCatalogExtraArgsInCinemetaFormat() {
        val url = AddonUrl.resourceUrl(
            baseUrl = "https://example.com/addon",
            resource = "catalog",
            type = "movie",
            id = "top",
            extra = linkedMapOf("search" to "game of thrones", "skip" to "0"),
        )

        assertEquals(
            "https://example.com/addon/catalog/movie/top/search=game%20of%20thrones&skip=0.json",
            url,
        )
    }

    @Test
    fun keepsColonInVideoIds() {
        assertEquals(
            "https://example.com/stream/series/tt1234567:1:1.json",
            AddonUrl.resourceUrl("https://example.com", "stream", "series", "tt1234567:1:1"),
        )
    }

    @Test
    fun encodesSeparatorsInsideExtraArgValues() {
        val url = AddonUrl.resourceUrl(
            baseUrl = "https://example.com",
            resource = "catalog",
            type = "movie",
            id = "top",
            extra = mapOf("search" to "a&b=c +d"),
        )

        assertEquals("https://example.com/catalog/movie/top/search=a%26b%3Dc%20%2Bd.json", url)
    }
}
