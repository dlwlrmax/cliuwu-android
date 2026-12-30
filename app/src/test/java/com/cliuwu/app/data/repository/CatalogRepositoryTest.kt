package com.cliuwu.app.data.repository

import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.addon.AddonManifest
import com.cliuwu.app.data.addon.CatalogDef
import com.cliuwu.app.data.addon.ExtraProp
import com.cliuwu.app.data.addon.ManifestResource
import com.cliuwu.app.data.addon.Stream
import com.cliuwu.app.data.addon.StreamBehaviorHints
import com.cliuwu.app.data.addon.Subtitle
import com.cliuwu.app.data.catalog.StreamOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CatalogRepositoryTest {

    private lateinit var server: MockWebServer
    private val client = AddonClient(OkHttpClient())
    private val requestedPaths = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        requestedPaths.clear()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun ok(body: String): MockResponse = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun serve(responses: Map<String, MockResponse>) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                requestedPaths += path
                return responses[path] ?: MockResponse().setResponseCode(404)
            }
        }
    }

    private fun install(
        id: String,
        name: String,
        path: String,
        resources: List<ManifestResource> = listOf(
            ManifestResource("catalog", types = listOf("movie", "series")),
            ManifestResource("meta", types = listOf("movie", "series")),
        ),
        types: List<String> = listOf("movie", "series"),
        catalogs: List<CatalogDef> = emptyList(),
        idPrefixes: List<String>? = listOf("tt"),
        enabled: Boolean = true,
        position: Int = 0,
    ): InstalledAddon = InstalledAddon(
        baseUrl = server.url(path).toString().trimEnd('/'),
        manifest = AddonManifest(
            id = id,
            name = name,
            version = "1.0.0",
            types = types,
            resources = resources,
            catalogs = catalogs,
            idPrefixes = idPrefixes.orEmpty(),
        ),
        enabled = enabled,
        position = position,
    )

    private fun metaJson(id: String, name: String, type: String = "movie"): String =
        """{"id":"$id","type":"$type","name":"$name","releaseInfo":"2024","imdbRating":"7.5"}"""

    private fun catalogJson(vararg metas: String): String =
        """{"metas":[${metas.joinToString(",")}]}"""

    private fun catalogMetaPath(base: String, type: String, catalogId: String, extra: String = ""): String =
        "/$base/catalog/$type/$catalogId${if (extra.isEmpty()) "" else "/$extra"}.json"

    @Test
    fun homeRowsUseEnabledOptionalExtraCatalogsAndFetchLimit() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "Catalog A",
                path = "/a",
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "top",
                        name = "Popular",
                        extra = listOf(ExtraProp("search"), ExtraProp("genre", options = listOf("Action"))),
                    ),
                    CatalogDef(
                        type = "movie",
                        id = "year",
                        name = "New",
                        extra = listOf(ExtraProp("genre", isRequired = true, options = listOf("2026"))),
                    ),
                    CatalogDef(type = "series", id = "top", name = "Popular", extra = listOf(ExtraProp("search"))),
                ),
            ),
            install(
                id = "off",
                name = "Disabled",
                path = "/off",
                position = 1,
                enabled = false,
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        serve(
            mapOf(
                catalogMetaPath("a", "movie", "top") to ok(catalogJson(metaJson("tt1", "Movie One"), metaJson("tt2", "Movie Two"))),
                catalogMetaPath("a", "series", "top") to ok(catalogJson(metaJson("tt3", "Show One", "series"))),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val rows = repository.homeRows(maxRows = 4, perRow = 1)

        assertEquals(2, rows.size)
        assertEquals(listOf("movie" to "top", "series" to "top"), rows.map { it.source.catalog.type to it.source.catalog.id })
        assertEquals(1, rows[0].items.size)
        assertEquals("Movie One", rows[0].items.single().name)
        assertEquals("Show One", rows[1].items.single().name)
        assertEquals(
            setOf(catalogMetaPath("a", "movie", "top"), catalogMetaPath("a", "series", "top")),
            requestedPaths.toSet(),
        )
    }

    @Test
    fun browseSendsGenreOnlyToSupportingCatalogsAndDeduplicates() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "top",
                        name = "Popular",
                        extra = listOf(ExtraProp("genre", options = listOf("Action", "Drama")), ExtraProp("search")),
                    ),
                ),
            ),
            install(
                id = "b",
                name = "B",
                path = "/b",
                position = 1,
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "top",
                        name = "Popular",
                        extra = listOf(ExtraProp("genre", options = listOf("Action", "Sci-Fi"))),
                    ),
                ),
            ),
            install(
                id = "c",
                name = "C",
                path = "/c",
                position = 2,
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        serve(
            mapOf(
                catalogMetaPath("a", "movie", "top", "genre=Action") to ok(
                    catalogJson(metaJson("tt1", "Shared"), metaJson("tt2", "Only A")),
                ),
                catalogMetaPath("b", "movie", "top", "genre=Action") to ok(
                    catalogJson(metaJson("tt1", "Shared"), metaJson("tt3", "Only B")),
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val items = repository.browse(type = "movie", genre = "Action")
        val genres = repository.genres("movie")

        assertEquals(listOf("tt1", "tt2", "tt3"), items.map { it.id })
        assertEquals(
            setOf(
                catalogMetaPath("a", "movie", "top", "genre=Action"),
                catalogMetaPath("b", "movie", "top", "genre=Action"),
            ),
            requestedPaths.toSet(),
        )
        assertEquals(listOf("Action", "Drama", "Sci-Fi"), genres)
    }

    @Test
    fun searchFansOutOnlyToSearchableCatalogsAndEncodesQuery() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", extra = listOf(ExtraProp("search")))),
            ),
            install(
                id = "b",
                name = "B",
                path = "/b",
                position = 1,
                catalogs = listOf(CatalogDef(type = "movie", id = "top", extra = listOf(ExtraProp("search")))),
            ),
            install(
                id = "c",
                name = "C",
                path = "/c",
                position = 2,
                catalogs = listOf(CatalogDef(type = "movie", id = "top")),
            ),
        )
        val extra = "search=game%20of%20thrones"
        serve(
            mapOf(
                catalogMetaPath("a", "movie", "top", extra) to ok(
                    catalogJson(metaJson("tt1", "Game")),
                ),
                catalogMetaPath("b", "movie", "top", extra) to ok(
                    catalogJson(metaJson("tt1", "Game"), metaJson("tt2", "Thrones")),
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val results = repository.search("game of thrones", "movie")

        assertEquals(listOf("tt1", "tt2"), results.map { it.id })
        assertEquals(
            setOf(
                catalogMetaPath("a", "movie", "top", extra),
                catalogMetaPath("b", "movie", "top", extra),
            ),
            requestedPaths.toSet(),
        )
        assertFalse(requestedPaths.any { it.startsWith("/c/") })
    }

    @Test
    fun searchWithBlankQueryReturnsEmptyWithoutRequests() = runBlocking {
        serve(emptyMap())
        val repository = CatalogRepository(client) { emptyList() }

        assertTrue(repository.search("   ", "movie").isEmpty())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun fetchMetaUsesOnlySupportingEnabledAddon() = runBlocking {
        val metaAddonResources = listOf(ManifestResource("meta", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(
                id = "off",
                name = "Disabled",
                path = "/off",
                resources = metaAddonResources,
                types = listOf("movie"),
                enabled = false,
            ),
            install(
                id = "series",
                name = "Series Only",
                path = "/series",
                resources = listOf(ManifestResource("meta", types = listOf("series"), idPrefixes = listOf("tt"))),
                types = listOf("series"),
                position = 1,
            ),
            install(
                id = "ok",
                name = "Movie Meta",
                path = "/ok",
                resources = metaAddonResources,
                types = listOf("movie"),
                position = 2,
            ),
        )
        serve(
            mapOf(
                "/ok/meta/movie/tt123.json" to ok(
                    """{"meta":{"id":"tt123","type":"movie","name":"Real Movie","poster":"https://example.com/p.jpg","imdbRating":"7.8","genres":["Drama"]}}""",
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val detail = repository.fetchMeta("movie", "tt123")

        assertEquals("Movie Meta", detail.addonName)
        assertEquals("tt123", detail.meta.id)
        assertEquals("Real Movie", detail.meta.name)
        assertEquals(listOf("/ok/meta/movie/tt123.json"), requestedPaths)
    }

    @Test
    fun fetchMetaFallsBackToNextAddonAfterError() = runBlocking {
        val resources = listOf(ManifestResource("meta", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "bad", name = "Bad", path = "/bad", resources = resources, types = listOf("movie")),
            install(
                id = "good",
                name = "Good",
                path = "/good",
                resources = resources,
                types = listOf("movie"),
                position = 1,
            ),
        )
        serve(
            mapOf(
                "/bad/meta/movie/tt9.json" to MockResponse().setResponseCode(500),
                "/good/meta/movie/tt9.json" to ok(
                    """{"meta":{"id":"tt9","type":"movie","name":"Fallback Movie"}}""",
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val detail = repository.fetchMeta("movie", "tt9")

        assertEquals("Good", detail.addonName)
        assertEquals("Fallback Movie", detail.meta.name)
        assertEquals(2, requestedPaths.size)
    }

    @Test
    fun fetchMetaWithoutSupportingAddonThrows() {
        serve(emptyMap())
        val repository = CatalogRepository(client) { emptyList() }

        assertThrows(NoAddonSourceException::class.java) {
            runBlocking { repository.fetchMeta("movie", "tt123") }
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun fetchStreamsAggregatesStreamsAndSurfacesRedactedErrorsWithoutRequestingSubtitles() = runBlocking {
        val streamResource = listOf(ManifestResource("stream", types = listOf("movie"), idPrefixes = listOf("tt")))
        val subtitleResource = listOf(ManifestResource("subtitles", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "stream", name = "Stream Addon", path = "/stream", resources = streamResource, types = listOf("movie")),
            install(
                id = "bad",
                name = "Bad Addon",
                path = "/bad",
                resources = streamResource,
                types = listOf("movie"),
                position = 1,
            ),
            install(
                id = "sub",
                name = "Sub Addon",
                path = "/sub",
                resources = subtitleResource,
                types = listOf("movie"),
                position = 2,
            ),
        )
        serve(
            mapOf(
                "/stream/stream/movie/tt1.json" to ok(
                    """
                    {
                      "streams": [
                        {"name":"TorBox","description":"[Cached] 1080p WEB-DL\n4.2 GB","url":"https://store.torbox.example/v.mkv",
                         "subtitles":[{"id":"e1","url":"https://embedded.example/en.srt","lang":"eng","label":"English"}],
                         "behaviorHints":{"filename":"Movie.1080p.mkv","videoSize":4200000000}},
                        {"name":"Torrentio","title":"720p HDTV","infoHash":"abc123"}
                      ]
                    }
                    """.trimIndent(),
                ),
                "/bad/stream/movie/tt1.json" to MockResponse().setResponseCode(500),
                "/sub/subtitles/movie/tt1/videoID=tt1.json" to ok(
                    """{"subtitles":[{"id":"s1","url":"https://sub.example/vi.srt","lang":"vie","label":"Tiếng Việt"}]}""",
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val result = repository.fetchStreams("movie", "tt1")

        assertEquals(2, result.streams.size)
        assertEquals("Stream Addon", result.streams[0].addonName)
        assertTrue(result.streams[0].isPlayable)
        assertTrue(result.streams[0].isCached)
        assertFalse(result.streams[1].isPlayable)
        assertEquals(1, result.streams[0].stream.subtitles.size)
        assertEquals("English", result.streams[0].stream.subtitles.single().label)
        assertEquals(1, result.errors.size)
        assertTrue(result.errors.single().contains("500"))
        assertFalse(result.errors.single().contains("/bad"))
        assertEquals(
            setOf(
                "/stream/stream/movie/tt1.json",
                "/bad/stream/movie/tt1.json",
            ),
            requestedPaths.toSet(),
        )
    }

    @Test
    fun fetchSubtitlesMergesEmbeddedAndExternalWithHashPathAndDedupes() = runBlocking {
        val subtitleResource = listOf(ManifestResource("subtitles", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "sub", name = "Sub Addon", path = "/sub", resources = subtitleResource, types = listOf("movie")),
            install(
                id = "off",
                name = "Disabled",
                path = "/off",
                resources = subtitleResource,
                types = listOf("movie"),
                enabled = false,
                position = 1,
            ),
        )
        serve(
            mapOf(
                "/sub/subtitles/movie/hash123/videoID=tt1&videoSize=4200000000.json" to ok(
                    """
                    {"subtitles":[
                      {"id":"dup","url":"https://embedded.example/en.srt","lang":"eng","label":"Duplicate"},
                      {"id":"s1","url":"https://sub.example/vi.srt","lang":"vie","label":"Tiếng Việt"}
                    ]}
                    """.trimIndent(),
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }
        val option = StreamOption(
            addonName = "Embedded Addon",
            stream = Stream(
                name = "TorBox",
                url = "https://store.example/v.mkv",
                subtitles = listOf(
                    Subtitle(id = "e1", url = "https://embedded.example/en.srt", lang = "eng", label = "English"),
                ),
                behaviorHints = StreamBehaviorHints(videoHash = "hash123", videoSize = 4200000000L),
            ),
            index = 0,
        )

        val result = repository.fetchSubtitles(type = "movie", videoId = "tt1", option = option)

        assertEquals(
            listOf("https://embedded.example/en.srt", "https://sub.example/vi.srt"),
            result.subtitles.map { it.subtitle.url },
        )
        assertEquals("Embedded Addon", result.subtitles[0].addonName)
        assertEquals("English", result.subtitles[0].subtitle.label)
        assertEquals("Sub Addon", result.subtitles[1].addonName)
        assertTrue(result.errors.isEmpty())
        assertEquals(
            listOf("/sub/subtitles/movie/hash123/videoID=tt1&videoSize=4200000000.json"),
            requestedPaths,
        )
    }

    @Test
    fun fetchSubtitlesFallsBackToVideoIdWithoutHash() = runBlocking {
        val subtitleResource = listOf(ManifestResource("subtitles", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "sub", name = "Sub Addon", path = "/sub", resources = subtitleResource, types = listOf("movie")),
        )
        serve(
            mapOf(
                "/sub/subtitles/movie/tt1/videoID=tt1.json" to ok(
                    """{"subtitles":[{"id":"s1","url":"https://sub.example/vi.srt","lang":"vie","label":"Tiếng Việt"}]}""",
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }
        val option = StreamOption(
            addonName = "Embedded Addon",
            stream = Stream(name = "Legacy", url = "https://legacy.example/v.mkv"),
            index = 0,
        )

        val result = repository.fetchSubtitles(type = "movie", videoId = "tt1", option = option)

        assertEquals("Sub Addon", result.subtitles.single().addonName)
        assertTrue(result.errors.isEmpty())
        assertEquals(listOf("/sub/subtitles/movie/tt1/videoID=tt1.json"), requestedPaths)
    }

    @Test
    fun fetchSubtitlesCollectsRedactedErrorsPerAddon() = runBlocking {
        val subtitleResource = listOf(ManifestResource("subtitles", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "bad", name = "Bad Sub", path = "/bad", resources = subtitleResource, types = listOf("movie")),
            install(
                id = "good",
                name = "Good Sub",
                path = "/good",
                resources = subtitleResource,
                types = listOf("movie"),
                position = 1,
            ),
        )
        serve(
            mapOf(
                "/bad/subtitles/movie/tt1/videoID=tt1.json" to MockResponse().setResponseCode(500),
                "/good/subtitles/movie/tt1/videoID=tt1.json" to ok(
                    """{"subtitles":[{"id":"s1","url":"https://good.example/vi.srt","lang":"vie"}]}""",
                ),
            ),
        )
        val repository = CatalogRepository(client) { addons }
        val option = StreamOption(
            addonName = "Embedded Addon",
            stream = Stream(name = "TorBox", url = "https://store.example/v.mkv"),
            index = 0,
        )

        val result = repository.fetchSubtitles(type = "movie", videoId = "tt1", option = option)

        assertEquals("Good Sub", result.subtitles.single().addonName)
        assertEquals(1, result.errors.size)
        assertTrue(result.errors.single().contains("Bad Sub"))
        assertTrue(result.errors.single().contains("500"))
        assertFalse(result.errors.single().contains("/bad"))
    }

    @Test
    fun fetchSubtitlesRethrowsCancellationInsteadOfRecordingError() = runBlocking {
        val timeoutClient = AddonClient(
            OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build(),
        )
        val subtitleResource = listOf(ManifestResource("subtitles", types = listOf("movie"), idPrefixes = listOf("tt")))
        val addons = listOf(
            install(id = "sub", name = "Sub Addon", path = "/sub", resources = subtitleResource, types = listOf("movie")),
        )
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val repository = CatalogRepository(timeoutClient) { addons }
        val option = StreamOption(
            addonName = "Embedded Addon",
            stream = Stream(name = "TorBox", url = "https://store.example/v.mkv"),
            index = 0,
        )

        val job = launch(Dispatchers.Default) {
            repository.fetchSubtitles(type = "movie", videoId = "tt1", option = option)
        }
        assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        withTimeout(1500) { job.cancelAndJoin() }

        assertTrue(job.isCancelled)
    }

    @Test
    fun homeRowsThrowsCatalogUnavailableWhenAllSourcesFail() {
        val addons = listOf(
            install(
                id = "a",
                name = "Catalog A",
                path = "/a",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        serve(mapOf("/a/catalog/movie/top.json" to MockResponse().setResponseCode(500)))
        val repository = CatalogRepository(client) { addons }

        val error = assertThrows(CatalogUnavailableException::class.java) {
            runBlocking { repository.homeRows() }
        }

        assertEquals(1, error.errors.size)
        assertTrue(error.errors.single().contains("Catalog A"))
        assertTrue(error.errors.single().contains("500"))
        assertFalse(error.errors.single().contains("/a"))
        assertTrue(error.message.orEmpty().contains("500"))
        assertFalse(error.message.orEmpty().contains("/a"))
    }

    @Test
    fun homeRowsReturnsPartialResultsWhenSomeSourcesFail() = runBlocking {
        val addons = listOf(
            install(
                id = "bad",
                name = "Bad Catalog",
                path = "/bad",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
            install(
                id = "good",
                name = "Good Catalog",
                path = "/good",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
                position = 1,
            ),
        )
        serve(
            mapOf(
                "/bad/catalog/movie/top.json" to MockResponse().setResponseCode(500),
                "/good/catalog/movie/top.json" to ok(catalogJson(metaJson("tt1", "Good Movie"))),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val rows = repository.homeRows()

        assertEquals(1, rows.size)
        assertEquals("Good Catalog", rows.single().source.addon.displayName)
        assertEquals("Good Movie", rows.single().items.single().name)
    }

    @Test
    fun homeRowsWithEmptyCatalogReturnsNoRowWithoutError() = runBlocking {
        val addons = listOf(
            install(
                id = "empty",
                name = "Empty Catalog",
                path = "/empty",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        serve(mapOf("/empty/catalog/movie/top.json" to ok(catalogJson())))
        val repository = CatalogRepository(client) { addons }

        assertTrue(repository.homeRows().isEmpty())
    }

    @Test
    fun browseThrowsCatalogUnavailableWhenAllSourcesFail() {
        val addons = listOf(
            install(
                id = "a",
                name = "Catalog A",
                path = "/a",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        serve(mapOf("/a/catalog/movie/top.json" to MockResponse().setResponseCode(500)))
        val repository = CatalogRepository(client) { addons }

        val error = assertThrows(CatalogUnavailableException::class.java) {
            runBlocking { repository.browse(type = "movie") }
        }

        assertEquals(1, error.errors.size)
        assertTrue(error.errors.single().contains("500"))
        assertFalse(error.errors.single().contains("/a"))
        assertFalse(error.message.orEmpty().contains("/a"))
    }

    @Test
    fun browseReturnsPartialResultsWhenSomeSourcesFail() = runBlocking {
        val addons = listOf(
            install(
                id = "bad",
                name = "Bad",
                path = "/bad",
                catalogs = listOf(CatalogDef(type = "movie", id = "top")),
            ),
            install(
                id = "good",
                name = "Good",
                path = "/good",
                catalogs = listOf(CatalogDef(type = "movie", id = "top")),
                position = 1,
            ),
        )
        serve(
            mapOf(
                "/bad/catalog/movie/top.json" to MockResponse().setResponseCode(500),
                "/good/catalog/movie/top.json" to ok(catalogJson(metaJson("tt1", "Good Movie"))),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        assertEquals(listOf("tt1"), repository.browse(type = "movie").map { it.id })
    }

    @Test
    fun searchThrowsCatalogUnavailableWhenAllSourcesFail() {
        val addons = listOf(
            install(
                id = "a",
                name = "Search A",
                path = "/a",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", extra = listOf(ExtraProp("search")))),
            ),
        )
        serve(mapOf("/a/catalog/movie/top/search=x.json" to MockResponse().setResponseCode(500)))
        val repository = CatalogRepository(client) { addons }

        val error = assertThrows(CatalogUnavailableException::class.java) {
            runBlocking { repository.search("x", "movie") }
        }

        assertEquals(1, error.errors.size)
        assertTrue(error.errors.single().contains("500"))
        assertFalse(error.errors.single().contains("/a"))
        assertFalse(error.message.orEmpty().contains("/a"))
    }

    @Test
    fun homeRowsWithNoSourcesReturnsEmptyWithoutThrow() = runBlocking {
        serve(emptyMap())
        val repository = CatalogRepository(client) { emptyList() }

        assertTrue(repository.homeRows().isEmpty())
        assertTrue(repository.browse("movie").isEmpty())
        assertTrue(repository.search("x", "movie").isEmpty())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun browseSkipsCatalogsWithOtherRequiredExtras() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "skipCoord",
                        extra = listOf(ExtraProp("genre"), ExtraProp("skip", isRequired = true)),
                    ),
                    CatalogDef(
                        type = "movie",
                        id = "genreOk",
                        extra = listOf(ExtraProp("genre"), ExtraProp("skip")),
                    ),
                    CatalogDef(
                        type = "movie",
                        id = "genreReq",
                        extra = listOf(ExtraProp("genre", isRequired = true)),
                    ),
                ),
            ),
        )
        serve(
            mapOf(
                "/a/catalog/movie/genreOk/genre=Action.json" to ok(catalogJson(metaJson("tt1", "Ok"))),
                "/a/catalog/movie/genreReq/genre=Action.json" to ok(catalogJson(metaJson("tt2", "Req"))),
            ),
        )
        val repository = CatalogRepository(client) { addons }

        val items = repository.browse(type = "movie", genre = "Action")

        assertEquals(listOf("tt1", "tt2"), items.map { it.id })
        assertEquals(
            setOf(
                "/a/catalog/movie/genreOk/genre=Action.json",
                "/a/catalog/movie/genreReq/genre=Action.json",
            ),
            requestedPaths.toSet(),
        )
        assertFalse(requestedPaths.any { it.contains("skipCoord") })
    }

    @Test
    fun browseWithoutGenreSkipsCatalogsWithRequiredExtras() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "req",
                        extra = listOf(ExtraProp("genre", isRequired = true)),
                    ),
                    CatalogDef(type = "movie", id = "plain"),
                ),
            ),
        )
        serve(mapOf("/a/catalog/movie/plain.json" to ok(catalogJson(metaJson("tt1", "Plain")))))
        val repository = CatalogRepository(client) { addons }

        val items = repository.browse(type = "movie")

        assertEquals(listOf("tt1"), items.map { it.id })
        assertEquals(listOf("/a/catalog/movie/plain.json"), requestedPaths)
    }

    @Test
    fun searchSkipsCatalogsWithOtherRequiredExtras() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(
                    CatalogDef(
                        type = "movie",
                        id = "skipCoord",
                        extra = listOf(ExtraProp("search"), ExtraProp("skip", isRequired = true)),
                    ),
                    CatalogDef(
                        type = "movie",
                        id = "yearReq",
                        extra = listOf(ExtraProp("search"), ExtraProp("year", isRequired = true)),
                    ),
                    CatalogDef(
                        type = "movie",
                        id = "searchOk",
                        extra = listOf(ExtraProp("search", isRequired = true)),
                    ),
                ),
            ),
        )
        serve(mapOf("/a/catalog/movie/searchOk/search=x.json" to ok(catalogJson(metaJson("tt1", "Hit")))))
        val repository = CatalogRepository(client) { addons }

        val results = repository.search("x", "movie")

        assertEquals(listOf("tt1"), results.map { it.id })
        assertEquals(listOf("/a/catalog/movie/searchOk/search=x.json"), requestedPaths)
    }

    @Test
    fun fetchStreamsWithoutAddonsReturnsEmptyResult() = runBlocking {
        serve(emptyMap())
        val repository = CatalogRepository(client) { emptyList() }

        val result = repository.fetchStreams("movie", "tt1")

        assertTrue(result.streams.isEmpty())
        assertTrue(result.errors.isEmpty())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun homeRowsFetchesAddonCatalogsConcurrentlyAndKeepsOrder() = runBlocking {
        val addons = listOf(
            install(
                id = "a",
                name = "A",
                path = "/a",
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
            install(
                id = "b",
                name = "B",
                path = "/b",
                position = 1,
                catalogs = listOf(CatalogDef(type = "movie", id = "top", name = "Popular")),
            ),
        )
        val secondStarted = CountDownLatch(1)
        val firstSawSecond = AtomicBoolean(false)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                when (request.path) {
                    "/a/catalog/movie/top.json" -> {
                        firstSawSecond.set(secondStarted.await(2, TimeUnit.SECONDS))
                        ok(catalogJson(metaJson("tt1", "Movie A")))
                    }
                    "/b/catalog/movie/top.json" -> {
                        secondStarted.countDown()
                        ok(catalogJson(metaJson("tt2", "Movie B")))
                    }
                    else -> MockResponse().setResponseCode(404)
                }
        }
        val repository = CatalogRepository(client) { addons }

        val rows = repository.homeRows(maxRows = 4)

        assertTrue("addon requests should overlap", firstSawSecond.get())
        assertEquals(
            listOf("tt1", "tt2"),
            rows.map { it.items.single().id },
        )
    }
}
