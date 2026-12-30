package com.cliuwu.app.data.update

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateDownloaderTest {
    private lateinit var server: MockWebServer
    private lateinit var tempDir: File
    private val bytes = "fake-apk-bytes".toByteArray()
    private val sha = sha256HexForTest(bytes)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = Files.createTempDirectory("cliuwu-update-test").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun downloadsAndVerifiesSha256WithProgress() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))
        val target = File(tempDir, "updates/cliuwu-v0.1.1.apk")
        val progress = mutableListOf<Pair<Long, Long>>()
        val update = update(sha = sha)

        val result = downloader().download(update, target) { done, total ->
            progress += done to total
        }

        assertEquals(target, result)
        assertArrayEquals(bytes, target.readBytes())
        assertTrue(progress.isNotEmpty())
        assertEquals(bytes.size.toLong(), progress.last().first)
        assertFalse(File(target.parentFile, target.name + ".part").exists())
    }

    @Test
    fun rejectsWrongDigestAndDeletesPartialFile() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))
        val target = File(tempDir, "cliuwu-v0.1.1.apk")
        val update = update(sha = "0".repeat(64))

        assertThrows(UpdateException::class.java) {
            runBlocking { downloader().download(update, target) { _, _ -> } }
        }
        assertFalse(target.exists())
        assertFalse(File(target.parentFile, target.name + ".part").exists())
    }

    @Test
    fun fetchesAndUsesSha256Sidecar() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("$sha  cliuwu-android-arm64-v8a.apk\n"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))
        val target = File(tempDir, "cliuwu-v0.1.1.apk")
        val update = update(sha = null, checksumUrl = server.url("/cliuwu.apk.sha256").toString())

        val result = downloader().download(update, target) { _, _ -> }

        assertEquals(target, result)
        assertArrayEquals(bytes, target.readBytes())
        assertEquals("/cliuwu.apk.sha256", server.takeRequest().path)
        assertEquals("/apk", server.takeRequest().path)
    }

    @Test
    fun rejectsMalformedChecksumSidecar() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("not-a-checksum"))
        val target = File(tempDir, "cliuwu.apk")
        val update = update(sha = null, checksumUrl = server.url("/cliuwu.apk.sha256").toString())

        assertThrows(UpdateException::class.java) {
            runBlocking { downloader().download(update, target) { _, _ -> } }
        }
        assertFalse(target.exists())
    }

    @Test
    fun rejectsOversizedDownloadBeforeWriting() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(bytes)))
        val target = File(tempDir, "cliuwu.apk")
        val update = update(sha = sha)

        assertThrows(UpdateException::class.java) {
            runBlocking {
                downloader(maxBytes = 4L).download(update, target) { _, _ -> }
            }
        }
        assertFalse(target.exists())
    }

    @Test
    fun mapsHttpErrorAndNetworkFailureToUpdateException() {
        server.enqueue(MockResponse().setResponseCode(404))
        val target = File(tempDir, "cliuwu.apk")
        assertThrows(UpdateException::class.java) {
            runBlocking { downloader().download(update(sha = sha), target) { _, _ -> } }
        }

        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertThrows(UpdateException::class.java) {
            runBlocking { downloader().download(update(sha = sha), target) { _, _ -> } }
        }
        assertFalse(target.exists())
    }


    @Test
    fun rejectsRedirectToForeignHost() {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://evil.example/apk"))
        val target = File(tempDir, "cliuwu.apk")
        val strict = UpdateDownloader(
            httpClient = OkHttpClient(),
            urlValidator = { it },
        )
        assertThrows(UpdateException::class.java) {
            runBlocking { strict.download(update(sha = sha), target) { _, _ -> } }
        }
        assertFalse(target.exists())
        assertFalse(File(target.parentFile, target.name + ".part").exists())
    }

    @Test
    fun rejectsOversizedChunkedChecksumSidecar() {
        server.enqueue(MockResponse().setResponseCode(200).setChunkedBody("a".repeat(40), 4))
        val target = File(tempDir, "cliuwu.apk")
        val update = update(sha = null, checksumUrl = server.url("/sidecar").toString())
        val smallChecksum = UpdateDownloader(
            httpClient = OkHttpClient(),
            urlValidator = { it },
            redirectValidator = { it },
            maxChecksumBytes = 16,
        )
        assertThrows(UpdateException::class.java) {
            runBlocking { smallChecksum.download(update, target) { _, _ -> } }
        }
        assertFalse(target.exists())
    }

    @Test
    fun rejectsUnsafeChecksumSidecarUrl() {
        val target = File(tempDir, "cliuwu.apk")
        val update = AvailableUpdate(
            version = UpdateVersion(0, 1, 1),
            versionName = "0.1.1",
            tagName = "v0.1.1",
            releaseNotes = "notes",
            releasePageUrl = "https://github.com/dlwlrmax/cliuwu-android/releases/tag/v0.1.1",
            assetName = "cliuwu-android-arm64-v8a.apk",
            downloadUrl = "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-arm64-v8a.apk",
            sizeBytes = bytes.size.toLong(),
            sha256 = null,
            checksumUrl = "https://evil.example/cliuwu.apk.sha256",
        )
        val strict = UpdateDownloader(httpClient = OkHttpClient())
        assertThrows(UpdateException::class.java) {
            runBlocking { strict.download(update, target) { _, _ -> } }
        }
        assertFalse(target.exists())
    }

    @Test
    fun cancellationCancelsCallAndDeletesPartialFile() = runBlocking {
        val large = ByteArray(512 * 1024) { it.toByte() }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(large))
                .throttleBody(8 * 1024, 100, TimeUnit.MILLISECONDS),
        )
        val target = File(tempDir, "cliuwu.apk")
        val firstProgress = kotlinx.coroutines.CompletableDeferred<Unit>()
        val job = launch(Dispatchers.IO) {
            downloader(redirectValidator = { it }).download(update(sha = sha256HexForTest(large)), target) { done, _ ->
                if (done > 0L) firstProgress.complete(Unit)
            }
        }
        firstProgress.await()
        job.cancelAndJoin()
        assertFalse(target.exists())
        assertFalse(File(target.parentFile, target.name + ".part").exists())
    }

    @Test
    fun cancellationInterruptsStalledBodyReadPromptly() = runBlocking {
        val large = ByteArray(4096) { it.toByte() }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(large))
                .throttleBody(1, 200, TimeUnit.MILLISECONDS),
        )
        val client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
        val target = File(tempDir, "cliuwu-stalled.apk")
        val firstProgress = kotlinx.coroutines.CompletableDeferred<Unit>()
        val job = launch(Dispatchers.IO) {
            UpdateDownloader(
                httpClient = client,
                urlValidator = { it },
                redirectValidator = { it },
            ).download(update(sha = sha256HexForTest(large)), target) { done, _ ->
                if (done > 0L) firstProgress.complete(Unit)
            }
        }
        firstProgress.await()
        val cancelled = withTimeoutOrNull(1500) {
            job.cancelAndJoin()
            true
        } ?: false
        if (!cancelled) job.cancel()
        assertTrue("Cancellation should not wait for stalled body read", cancelled)
        assertFalse(target.exists())
        assertFalse(File(target.parentFile, target.name + ".part").exists())
    }

    private fun downloader(
        maxBytes: Long = MAX_UPDATE_BYTES,
        redirectValidator: (String) -> String = { it },
    ) = UpdateDownloader(
        httpClient = OkHttpClient(),
        maxBytes = maxBytes,
        urlValidator = { it },
        redirectValidator = redirectValidator,
    )
    private fun update(sha: String?, checksumUrl: String? = null) = AvailableUpdate(
        version = UpdateVersion(0, 1, 1),
        versionName = "0.1.1",
        tagName = "v0.1.1",
        releaseNotes = "notes",
        releasePageUrl = "https://github.com/dlwlrmax/cliuwu-android/releases/tag/v0.1.1",
        assetName = "cliuwu-android-arm64-v8a.apk",
        downloadUrl = server.url("/apk").toString(),
        sizeBytes = bytes.size.toLong(),
        sha256 = sha,
        checksumUrl = checksumUrl,
    )

    private fun sha256HexForTest(data: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(data)
            .joinToString("") { "%02x".format(it) }
}
