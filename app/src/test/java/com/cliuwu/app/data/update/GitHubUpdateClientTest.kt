package com.cliuwu.app.data.update

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GitHubUpdateClientTest {
    private lateinit var server: MockWebServer
    private val sha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun client(
        redirectValidator: (String) -> String = ::validateUpdateRedirectUrl,
        maxReleaseJsonBytes: Int = 512 * 1024,
    ) = GitHubUpdateClient(
        httpClient = OkHttpClient(),
        apiUrl = server.url("/releases/latest").toString(),
        redirectValidator = redirectValidator,
        maxReleaseJsonBytes = maxReleaseJsonBytes,
    )

    @Test
    fun reportsAvailableReleaseWithDigestAndSendsGitHubHeaders() = runBlocking {
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.1", digest = "sha256:$sha")))

        val result = client().checkForUpdate("0.1.0", listOf("arm64-v8a"))

        val update = (result as UpdateCheck.Available).update
        assertEquals("0.1.1", update.versionName)
        assertEquals("v0.1.1", update.tagName)
        assertEquals("cliuwu-android-arm64-v8a.apk", update.assetName)
        assertEquals(sha, update.sha256)
        assertNull(update.checksumUrl)
        assertEquals("Bản sửa lỗi", update.releaseNotes)
        assertEquals("https://github.com/dlwlrmax/cliuwu-android/releases/tag/v0.1.1", update.releasePageUrl)

        val request = server.takeRequest()
        assertEquals("/releases/latest", request.path)
        assertEquals("application/vnd.github+json", request.getHeader("Accept"))
        assertEquals("cliuwu-android 0.1.0", request.getHeader("User-Agent"))
    }

    @Test
    fun fallsBackToSidecarChecksumAssetWhenDigestMissing() = runBlocking {
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.1", digest = null)))

        val result = client().checkForUpdate("0.1.0", listOf("arm64-v8a"))

        val update = (result as UpdateCheck.Available).update
        assertNull(update.sha256)
        assertTrue(update.checksumUrl!!.endsWith("cliuwu-android-arm64-v8a.apk.sha256"))
    }

    @Test
    fun rejectsReleaseWithoutAnyIntegrityMetadata() = runBlocking<Unit> {
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.1", digest = null, includeSidecar = false)))

        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    @Test
    fun returnsUpToDateForSameOrOlderRelease() = runBlocking {
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.0")))
        assertEquals(UpdateCheck.UpToDate, client().checkForUpdate("0.1.0", listOf("arm64-v8a")))

        server.enqueue(jsonResponse(releaseJson(version = "v0.0.9")))
        assertEquals(UpdateCheck.UpToDate, client().checkForUpdate("0.1.0", listOf("arm64-v8a")))
    }

    @Test
    fun returnsUpToDateForDraftRelease() = runBlocking {
        server.enqueue(jsonResponse(releaseJson(version = "v0.2.0", draft = true)))
        assertEquals(UpdateCheck.UpToDate, client().checkForUpdate("0.1.0", listOf("arm64-v8a")))
    }

    @Test
    fun rejectsOversizedChunkedReleaseResponse() {
        val body = releaseJson(version = "v0.1.1")
        server.enqueue(MockResponse().setResponseCode(200).setChunkedBody(body, 8))
        assertThrows(UpdateException::class.java) {
            runBlocking {
                client(maxReleaseJsonBytes = 32).checkForUpdate("0.1.0", listOf("arm64-v8a"))
            }
        }
    }

    @Test
    fun followsValidatedRedirectWithInjectedValidator() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/moved/latest"))
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.1")))
        val result = client(redirectValidator = { it }).checkForUpdate("0.1.0", listOf("arm64-v8a"))
        assertTrue(result is UpdateCheck.Available)
        assertEquals("/releases/latest", server.takeRequest().path)
        assertEquals("/moved/latest", server.takeRequest().path)
    }

    @Test
    fun rejectsRedirectToForeignHostAndHttp() {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://evil.example/latest"))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "http://localhost/latest"))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    @Test
    fun rejectsPrereleaseAndInvalidTag() = runBlocking<Unit> {
        server.enqueue(jsonResponse(releaseJson(version = "v0.2.0", prerelease = true)))
        assertEquals(UpdateCheck.UpToDate, client().checkForUpdate("0.1.0", listOf("arm64-v8a")))

        server.enqueue(jsonResponse(releaseJson(version = "nightly")))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    @Test
    fun treatsMissingReleaseAsUpToDate() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        assertEquals(UpdateCheck.UpToDate, client().checkForUpdate("0.1.0", listOf("arm64-v8a")))
    }

    @Test
    fun mapsHttpAndMalformedResponseErrorsToUpdateException() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(500).setBody("{}"))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }

        server.enqueue(MockResponse().setResponseCode(200).setBody("not json"))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    @Test
    fun wrapsNetworkFailure() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    @Test
    fun rejectsForeignAssetDownloadHost() = runBlocking<Unit> {
        server.enqueue(jsonResponse(releaseJson(version = "v0.1.1", url = "https://evil.example/app.apk")))
        assertThrows(UpdateException::class.java) {
            runBlocking { client().checkForUpdate("0.1.0", listOf("arm64-v8a")) }
        }
    }

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun releaseJson(
        version: String,
        digest: String? = "sha256:$sha",
        includeSidecar: Boolean = true,
        prerelease: Boolean = false,
        draft: Boolean = false,
        url: String? = null,
    ): String {
        val apkUrl = url ?: "https://github.com/dlwlrmax/cliuwu-android/releases/download/$version/cliuwu-android-arm64-v8a.apk"
        val sidecarUrl = url ?: "https://github.com/dlwlrmax/cliuwu-android/releases/download/$version/cliuwu-android-arm64-v8a.apk.sha256"
        val assets = buildList {
            add(
                """{"name":"cliuwu-android-arm64-v8a.apk","browser_download_url":"$apkUrl","size":12345${digest?.let { ""","digest":"$it"""" } ?: ""}}"""
            )
            if (includeSidecar) {
                add("""{"name":"cliuwu-android-arm64-v8a.apk.sha256","browser_download_url":"$sidecarUrl","size":80}""")
            }
        }.joinToString(",")
        return """{
            "tag_name":"$version",
            "name":"cliuwu $version",
            "body":"Bản sửa lỗi",
            "html_url":"https://github.com/dlwlrmax/cliuwu-android/releases/tag/$version",
            "draft":$draft,
            "prerelease":$prerelease,
            "assets":[$assets]
        }"""
    }
}
