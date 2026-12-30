package com.cliuwu.app.data.repository

import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.local.AddonDao
import com.cliuwu.app.data.local.AddonEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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

class AddonRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var dao: FakeAddonDao
    private lateinit var repository: AddonRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dao = FakeAddonDao()
        repository = AddonRepository(AddonClient(OkHttpClient()), dao)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun manifestJson(id: String, name: String, version: String): String =
        """
        {
          "id": "$id",
          "version": "$version",
          "name": "$name",
          "description": "Repository test addon",
          "types": ["movie"],
          "resources": ["catalog"],
          "catalogs": []
        }
        """.trimIndent()

    private fun ok(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    @Test
    fun installStoresAddonAtNextPositionAndEnabledByDefault() = runBlocking {
        val firstUrl = server.url("/one/manifest.json").toString()
        val secondUrl = server.url("/two/manifest.json").toString()
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        server.enqueue(ok(manifestJson("two", "Addon Two", "1.0.0")))

        val first = repository.install(firstUrl)
        val second = repository.install(secondUrl)

        assertEquals("one", first.manifest.id)
        assertTrue(first.enabled)
        assertEquals(0, first.position)
        assertTrue(first.baseUrl.endsWith("/one"))
        assertEquals("two", second.manifest.id)
        assertEquals(1, second.position)
        assertEquals(2, dao.rows.value.size)
    }

    @Test
    fun reinstallUpdatesManifestAndPreservesEnabledFlagAndPosition() = runBlocking {
        val base = server.url("/one/manifest.json").toString()
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        val installed = repository.install(base)
        repository.setEnabled(installed.baseUrl, false)

        server.enqueue(ok(manifestJson("one", "Addon One Updated", "2.0.0")))
        val updated = repository.install(base)

        assertEquals(1, dao.rows.value.size)
        assertEquals(installed.baseUrl, updated.baseUrl)
        assertEquals(0, updated.position)
        assertFalse(updated.enabled)
        assertEquals("Addon One Updated", updated.manifest.name)
        assertEquals("2.0.0", updated.manifest.version)
    }

    @Test
    fun refreshUpdatesManifestWithoutChangingEnabled() = runBlocking {
        val base = server.url("/one/manifest.json").toString()
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        val installed = repository.install(base)
        repository.setEnabled(installed.baseUrl, false)

        server.enqueue(ok(manifestJson("one", "Addon One Refreshed", "3.0.0")))
        val refreshed = repository.refresh(installed.baseUrl)

        assertFalse(refreshed.enabled)
        assertEquals(0, refreshed.position)
        assertEquals("Addon One Refreshed", refreshed.manifest.name)
        assertEquals("3.0.0", refreshed.manifest.version)
    }

    @Test
    fun setEnabledAndRemovePersistThroughDao() = runBlocking {
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        val installed = repository.install(server.url("/one/manifest.json").toString())

        repository.setEnabled(installed.baseUrl, false)
        assertFalse(repository.getAll().single().enabled)

        repository.remove(installed.baseUrl)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun refreshUnknownAddonFailsWithoutInstallingOrRequesting() {
        server.enqueue(ok(manifestJson("missing", "Missing", "1.0.0")))

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.refresh(server.url("/missing/manifest.json").toString()) }
        }
        assertEquals(0, server.requestCount)
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun corruptStoredManifestFallsBackToStoredColumns() = runBlocking {
        dao.rows.value = listOf(
            AddonEntity(
                baseUrl = "https://broken.example/addon",
                manifestId = "broken-id",
                name = "Broken Addon",
                description = "desc",
                version = "1.2.3",
                manifestJson = "{not-json",
                enabled = true,
                position = 0,
            ),
        )

        val loaded = repository.getAll()

        assertEquals(1, loaded.size)
        assertEquals("broken-id", loaded.single().manifest.id)
        assertEquals("Broken Addon", loaded.single().manifest.name)
        assertEquals("Broken Addon", loaded.single().displayName)
    }

    @Test
    fun observeAddonsDecodesStoredManifest() = runBlocking {
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        repository.install(server.url("/one/manifest.json").toString())

        val observed = repository.observeAddons().first()

        assertEquals(1, observed.size)
        assertEquals("Addon One", observed.single().displayName)
        assertEquals("one", observed.single().manifest.id)
    }

    @Test
    fun moveReordersAddonsAndIgnoresOutOfBounds() = runBlocking {
        server.enqueue(ok(manifestJson("one", "Addon One", "1.0.0")))
        server.enqueue(ok(manifestJson("two", "Addon Two", "1.0.0")))
        server.enqueue(ok(manifestJson("three", "Addon Three", "1.0.0")))
        val one = repository.install(server.url("/one/manifest.json").toString())
        repository.install(server.url("/two/manifest.json").toString())
        val three = repository.install(server.url("/three/manifest.json").toString())

        repository.move(three.baseUrl, -1)
        assertEquals(listOf("one", "three", "two"), repository.getAll().map { it.manifest.id })
        assertEquals(listOf(0, 1, 2), repository.getAll().map { it.position })

        repository.move(one.baseUrl, -1)
        assertEquals(listOf("one", "three", "two"), repository.getAll().map { it.manifest.id })
        repository.move(one.baseUrl, 1)
        assertEquals(listOf("three", "one", "two"), repository.getAll().map { it.manifest.id })
        assertEquals(listOf(0, 1, 2), repository.getAll().map { it.position })
        repository.move(one.baseUrl, -1)
        assertEquals(listOf("one", "three", "two"), repository.getAll().map { it.manifest.id })
    }
}

private class FakeAddonDao : AddonDao() {
    val rows = MutableStateFlow<List<AddonEntity>>(emptyList())

    override fun observeAll(): Flow<List<AddonEntity>> = rows

    override suspend fun getAll(): List<AddonEntity> = rows.value.sortedBy { it.position }

    override suspend fun getByUrl(baseUrl: String): AddonEntity? =
        rows.value.firstOrNull { it.baseUrl == baseUrl }

    override suspend fun maxPosition(): Int? = rows.value.maxOfOrNull { it.position }

    override suspend fun upsert(addon: AddonEntity) {
        rows.value = rows.value.filterNot { it.baseUrl == addon.baseUrl } + addon
    }

    override suspend fun deleteByUrl(baseUrl: String) {
        rows.value = rows.value.filterNot { it.baseUrl == baseUrl }
    }

    override suspend fun setEnabled(baseUrl: String, enabled: Boolean) {
        rows.value = rows.value.map { row ->
            if (row.baseUrl == baseUrl) row.copy(enabled = enabled) else row
        }
    }

    override suspend fun updatePosition(baseUrl: String, position: Int) {
        rows.value = rows.value.map { row ->
            if (row.baseUrl == baseUrl) row.copy(position = position) else row
        }
    }
}
