package com.cliuwu.app.data.addon

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AddonClientTest {

    private lateinit var server: MockWebServer
    private val client = AddonClient(OkHttpClient())

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun ok(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    @Test
    fun fetchManifestNormalizesInputAndRequestsManifestJson() = runBlocking {
        server.enqueue(ok(TestFixtures.read("manifest.json")))
        val addonUrl = server.url("/addon/manifest.json").toString()

        val manifest = client.fetchManifest(addonUrl)

        assertEquals("org.cliuwu.test", manifest.id)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/addon/manifest.json", request.path)
        assertEquals("application/json", request.getHeader("Accept"))
    }

    @Test
    fun fetchCatalogSendsExtraArgsAndParsesMetas() = runBlocking {
        server.enqueue(ok(TestFixtures.read("catalog.json")))
        val base = server.url("/addon").toString()

        val metas = client.fetchCatalog(
            addonUrl = base,
            type = "movie",
            catalogId = "top",
            extra = linkedMapOf("search" to "game of thrones", "skip" to "0"),
        )

        assertEquals(2, metas.size)
        assertEquals("Đêm Sâu Không Đáy", metas[0].name)
        assertEquals(
            "/addon/catalog/movie/top/search=game%20of%20thrones&skip=0.json",
            server.takeRequest().path,
        )
    }

    @Test
    fun fetchMetaParsesWrappedResponse() = runBlocking {
        server.enqueue(ok(TestFixtures.read("meta.json")))
        val base = server.url("/addon/").toString()

        val meta = client.fetchMeta(base, "series", "tt1234567")

        assertEquals("Đêm Sâu Không Đáy", meta.name)
        assertEquals(2, meta.videos.size)
        assertEquals("/addon/meta/series/tt1234567.json", server.takeRequest().path)
    }

    @Test
    fun fetchMetaAlsoAcceptsUnwrappedResponse() = runBlocking {
        server.enqueue(ok("""{"id":"tt42","type":"movie","name":"Direct Meta"}"""))
        val base = server.url("/addon").toString()

        val meta = client.fetchMeta(base, "movie", "tt42")

        assertEquals("Direct Meta", meta.name)
    }

    @Test
    fun fetchStreamsKeepsTorBoxUrlAndHeaders() = runBlocking {
        server.enqueue(ok(TestFixtures.read("streams.json")))
        val base = server.url("/addon").toString()

        val streams = client.fetchStreams(base, "series", "tt1234567:1:1")

        assertEquals(3, streams.size)
        assertEquals(
            "Bearer token-123",
            streams[0].requestHeaders()["Authorization"],
        )
        assertEquals("/addon/stream/series/tt1234567:1:1.json", server.takeRequest().path)
    }

    @Test
    fun fetchSubtitlesSendsVideoExtraArgs() = runBlocking {
        server.enqueue(ok(TestFixtures.read("subtitles.json")))
        val base = server.url("/addon").toString()

        val subtitles = client.fetchSubtitles(
            addonUrl = base,
            type = "movie",
            id = "tt1234567",
            extra = linkedMapOf("videoID" to "tt1234567", "videoSize" to "12345"),
        )

        assertEquals(2, subtitles.size)
        assertEquals("Tiếng Việt", subtitles[0].label)
        assertEquals(
            "/addon/subtitles/movie/tt1234567/videoID=tt1234567&videoSize=12345.json",
            server.takeRequest().path,
        )
    }

    @Test
    fun throwsHttpErrorForNon2xxResponse() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("server error"))
        val base = server.url("/addon").toString()

        val error = assertThrows(AddonException.HttpError::class.java) {
            runBlocking { client.fetchManifest(base) }
        }

        assertEquals(500, error.code)
        assertTrue(error.url.endsWith("/…"))
        assertFalse(error.url.contains("/addon"))
    }

    @Test
    fun throwsParseErrorForMalformedJson() {
        server.enqueue(ok("{not valid json"))
        val base = server.url("/addon").toString()

        val error = assertThrows(AddonException.ParseError::class.java) {
            runBlocking { client.fetchManifest(base) }
        }

        assertTrue(error.url.endsWith("/…"))
        assertFalse(error.url.contains("/addon"))
    }

    @Test
    fun mapsBodyReadFailureToNetworkError() {
        server.enqueue(
            ok("""{"id":"x","name":"${"x".repeat(4096)}"}""")
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY),
        )
        val base = server.url("/addon").toString()

        val error = assertThrows(AddonException.NetworkError::class.java) {
            runBlocking { client.fetchManifest(base) }
        }

        assertTrue(error.url.endsWith("/…"))
    }

    @Test
    fun nullListFieldsAreTreatedAsEmpty() = runBlocking {
        val base = server.url("/addon").toString()

        server.enqueue(ok("""{"metas":null}"""))
        assertTrue(client.fetchCatalog(base, "movie", "top").isEmpty())

        server.enqueue(ok("""{"streams":null}"""))
        assertTrue(client.fetchStreams(base, "movie", "tt1").isEmpty())

        server.enqueue(ok("""{"subtitles":null}"""))
        assertTrue(client.fetchSubtitles(base, "movie", "tt1").isEmpty())
    }

    @Test
    fun nullMetaIsParseError() {
        server.enqueue(ok("""{"meta":null}"""))
        val base = server.url("/addon").toString()

        assertThrows(AddonException.ParseError::class.java) {
            runBlocking { client.fetchMeta(base, "movie", "tt1") }
        }
    }

    @Test
    fun rejectsInvalidUrlBeforeMakingRequest() {
        assertThrows(AddonException.InvalidUrl::class.java) {
            runBlocking { client.fetchManifest("ftp://example.com/manifest.json") }
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun cancellingCallCancelsInFlightRequestPromptly() = runBlocking {
        val localServer = MockWebServer()
        localServer.start()
        val httpClient = OkHttpClient.Builder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
        val localClient = AddonClient(httpClient)
        try {
            localServer.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            val addonUrl = localServer.url("/addon/manifest.json").toString()

            val job = launch(Dispatchers.Default) {
                localClient.fetchManifest(addonUrl)
            }
            assertNotNull(localServer.takeRequest(2, TimeUnit.SECONDS))
            withTimeout(1500) { job.cancelAndJoin() }

            assertTrue(job.isCancelled)
        } finally {
            localServer.shutdown()
        }
    }
}
