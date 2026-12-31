package com.cliuwu.app.data.account

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StremioAccountClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: StremioAccountClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = StremioAccountClient(OkHttpClient(), baseUrl = server.url("/").toString())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun ok(body: String): MockResponse =
        MockResponse().setResponseCode(200).setBody(body)

    @Test
    fun loginSendsCredentialsAndParsesSession() = runBlocking {
        server.enqueue(
            ok("""{"result":{"authKey":"abc","user":{"email":"a@b.c","fullname":"An"}}}"""),
        )

        val session = client.login("a@b.c", "secret")

        assertEquals("abc", session.authKey)
        assertEquals("a@b.c", session.email)
        assertEquals("An", session.displayName)
        val request = server.takeRequest()
        assertEquals("/api/login", request.path)
        assertEquals("POST", request.method)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"type\":\"Login\""))
        assertTrue(body.contains("\"email\":\"a@b.c\""))
        assertFalse(request.path.orEmpty().contains("secret"))
    }

    @Test
    fun apiErrorUsesMessageWithoutLeakingResponse() = runBlocking {
        server.enqueue(ok("""{"error":{"message":"Invalid credentials"}}"""))
        val error = assertThrows(StremioAccountException::class.java) {
            runBlocking { client.loginWithToken("bad-token") }
        }
        assertTrue(error.message.orEmpty().contains("Invalid credentials"))
    }

    @Test
    fun addonsAndLibraryParseFlexibleEnvelopes() = runBlocking {
        server.enqueue(
            ok(
                """{"result":{"addons":[
                    {"transportUrl":"https://a.test/manifest.json"},
                    {"transportUrl":"https://b.test/manifest.json","flags":{"disabled":true}},
                    {"url":"https://c.test/manifest.json","flags":{"disabled":false}}
                ]}}""",
            ),
        )
        server.enqueue(
            ok(
                """{"result":[
                    {"_id":"tt1","name":"Movie","type":"movie","poster":"https://p.test/1.jpg",
                     "state":{"timeOffset":120000,"duration":600000,"video_id":"tt1","flaggedWatched":false},
                     "removed":false,"_mtime":"2026-01-01T00:00:00.000Z"},
                    {"_id":"tt2","name":"Gone","type":"series","removed":true}
                ]}""",
            ),
        )

        val addons = client.fetchAddons("key")
        assertEquals(3, addons.size)
        assertTrue(addons[0].enabled)
        assertFalse(addons[1].enabled)

        val library = client.fetchLibrary("key")
        assertEquals(2, library.size)
        assertEquals("tt1", library[0].id)
        assertEquals(120000L, library[0].positionMs)
        assertEquals(600000L, library[0].durationMs)
        assertEquals("tt1", library[0].videoId)
        assertTrue(library[1].removed)
    }

    @Test
    fun syncAddonsSkipsExistingAndInstallsMissing() = runBlocking {
        server.enqueue(
            ok(
                """{"result":{"addons":[
                    {"transportUrl":"https://existing.test/manifest.json"},
                    {"transportUrl":"https://new.test/manifest.json","flags":{"disabled":true}},
                    {"transportUrl":"not a url"}
                ]}}""",
            ),
        )
        val installed = mutableListOf<String>()
        val disabled = mutableListOf<Pair<String, Boolean>>()
        val target = object : StremioSyncTarget {
            override suspend fun existingAddonUrls(): Set<String> =
                setOf("https://existing.test")
            override suspend fun installAddon(url: String) { installed += url }
            override suspend fun setAddonEnabled(url: String, enabled: Boolean) {
                disabled += url to enabled
            }
            override suspend fun importFavorite(item: StremioLibraryItem) = Unit
            override suspend fun importProgress(item: StremioLibraryItem) = Unit
        }

        val summary = StremioSyncRepository(client).syncAddons("key", target)

        assertEquals(listOf("https://new.test"), installed)
        assertEquals(listOf("https://new.test" to false), disabled)
        assertEquals(1, summary.succeeded)
        assertEquals(1, summary.skipped)
        assertEquals(1, summary.failed)
    }

    @Test
    fun syncLibraryImportsFavoritesAndProgress() = runBlocking {
        server.enqueue(
            ok(
                """{"result":[
                    {"_id":"tt1","name":"Movie","type":"movie","state":{"timeOffset":60000,"duration":600000,"video_id":"tt1"}},
                    {"_id":"tt2","name":"Show","type":"series","state":{"timeOffset":0,"duration":0}},
                    {"_id":"tt3","name":"Removed","type":"movie","removed":true}
                ]}""",
            ),
        )
        val favorites = mutableListOf<String>()
        val progress = mutableListOf<String>()
        val target = object : StremioSyncTarget {
            override suspend fun existingAddonUrls(): Set<String> = emptySet()
            override suspend fun installAddon(url: String) = Unit
            override suspend fun setAddonEnabled(url: String, enabled: Boolean) = Unit
            override suspend fun importFavorite(item: StremioLibraryItem) { favorites += item.id }
            override suspend fun importProgress(item: StremioLibraryItem) { progress += item.id }
        }

        val summary = StremioSyncRepository(client).syncLibrary("key", target)

        assertEquals(listOf("tt1", "tt2"), favorites)
        assertEquals(listOf("tt1"), progress)
        assertEquals(2, summary.succeeded)
        assertEquals(0, summary.failed)
    }
}
