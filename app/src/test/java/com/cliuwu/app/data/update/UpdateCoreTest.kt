package com.cliuwu.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCoreTest {
    @Test
    fun parsesAndComparesSemanticVersions() {
        assertEquals(UpdateVersion(0, 1, 0), parseUpdateVersion("0.1.0"))
        assertEquals(UpdateVersion(1, 2, 3), parseUpdateVersion("v1.2.3"))
        assertNull(parseUpdateVersion("not-a-version"))
        assertNull(parseUpdateVersion("v1.2"))

        assertTrue(parseUpdateVersion("v0.1.1")!!.isNewerThan(parseUpdateVersion("0.1.0")!!))
        assertFalse(parseUpdateVersion("v0.1.0")!!.isNewerThan(parseUpdateVersion("0.1.0")!!))
        assertFalse(parseUpdateVersion("v0.0.9")!!.isNewerThan(parseUpdateVersion("0.1.0")!!))
        assertTrue(parseUpdateVersion("v1.0.0")!!.isNewerThan(parseUpdateVersion("0.99.99")!!))
    }

    @Test
    fun selectsArm64ApkForArm64Device() {
        val universal = asset("cliuwu-android-universal.apk", "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-universal.apk")
        val arm64 = asset("cliuwu-android-arm64-v8a.apk", "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-arm64-v8a.apk")
        val checksum = asset("cliuwu-android-arm64-v8a.apk.sha256", "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-arm64-v8a.apk.sha256")

        assertEquals(arm64, selectUpdateAsset(listOf(checksum, universal, arm64), listOf("arm64-v8a")))
        assertEquals(universal, selectUpdateAsset(listOf(universal), listOf("arm64-v8a")))
        assertEquals(universal, selectUpdateAsset(listOf(universal), listOf("x86_64")))
        assertThrows(UpdateException::class.java) {
            selectUpdateAsset(listOf(arm64), listOf("x86_64"))
        }
        assertThrows(UpdateException::class.java) {
            selectUpdateAsset(
                listOf(asset("cliuwu-android-x86_64.apk", url = "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-x86_64.apk")),
                listOf("x86"),
            )
        }
        val x86 = asset("cliuwu-android-x86.apk", url = "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-x86.apk")
        val x86_64 = asset("cliuwu-android-x86_64.apk", url = "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/cliuwu-android-x86_64.apk")
        assertEquals(x86, selectUpdateAsset(listOf(x86_64, x86), listOf("x86")))
    }

    @Test
    fun validatesRedirectHostsAndPorts() {
        assertEquals(
            "https://objects.githubusercontent.com/release-assets/1",
            validateUpdateRedirectUrl("https://objects.githubusercontent.com/release-assets/1"),
        )
        assertEquals(
            "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/app.apk",
            validateUpdateRedirectUrl("https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/app.apk"),
        )
        listOf(
            "http://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/app.apk",
            "https://evil.example/app.apk",
            "https://github.com.evil.example/app.apk",
            "https://github.com:8443/dlwlrmax/cliuwu-android/releases/download/v0.1.1/app.apk",
            "https://user@github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/app.apk",
        ).forEach { url ->
            assertThrows(UpdateException::class.java) { validateUpdateRedirectUrl(url) }
        }
    }

    @Test
    fun ignoresMalformedUnrelatedApkAsset() {
        val badUniversal = asset(
            name = "cliuwu-android-universal.apk",
            url = "https://evil.example/app.apk",
        )
        val arm64 = asset("cliuwu-android-arm64-v8a.apk")
        assertEquals(arm64, selectUpdateAsset(listOf(badUniversal, arm64), listOf("arm64-v8a")))
    }

    @Test
    fun rejectsUnsafeOrUnexpectedUpdateAssets() {
        val http = asset("cliuwu-android-universal.apk", "http://github.com/dlwlrmax/cliuwu-android/releases/download/v1/cliuwu-android-universal.apk")
        val foreign = asset("cliuwu-android-universal.apk", "https://evil.example/cliuwu-android-universal.apk")
        val wrongRepo = asset("cliuwu-android-universal.apk", "https://github.com/evil/repo/releases/download/v1/cliuwu-android-universal.apk")
        val notApk = asset("cliuwu-android-universal.apk.txt", "https://github.com/dlwlrmax/cliuwu-android/releases/download/v1/cliuwu-android-universal.apk.txt")

        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(http), listOf("arm64-v8a")) }
        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(foreign), listOf("arm64-v8a")) }
        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(wrongRepo), listOf("arm64-v8a")) }
        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(notApk), listOf("arm64-v8a")) }
    }

    @Test
    fun rejectsTraversalAndEncodedPathAssets() {
        val traversal = "https://github.com/dlwlrmax/cliuwu-android/releases/download/../../evil/release.apk"
        val encoded = "https://github.com/dlwlrmax/cliuwu-android/releases/download/%2e%2e/%2e%2e/evil/release.apk"
        listOf(traversal, encoded, "https://github.com/dlwlrmax/cliuwu-android/releases/download/v1/").forEach { url ->
            assertThrows(UpdateException::class.java) { validateUpdateAssetUrl(url) }
        }
    }

    @Test
    fun rejectsOversizedOrUnknownSizeAssets() {
        val tooLarge = asset(name = "cliuwu-android-universal.apk", sizeBytes = MAX_UPDATE_BYTES + 1)
        val unknown = asset(name = "cliuwu-android-universal.apk", sizeBytes = 0)
        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(tooLarge), listOf("arm64-v8a")) }
        assertThrows(UpdateException::class.java) { selectUpdateAsset(listOf(unknown), listOf("arm64-v8a")) }
    }

    @Test
    fun validatesSha256DigestFormat() {
        assertEquals("a".repeat(64), parseUpdateSha256("sha256:" + "a".repeat(64)))
        assertEquals("b".repeat(64), parseUpdateSha256("b".repeat(64)))
        assertThrows(UpdateException::class.java) { parseUpdateSha256("sha256:xyz") }
        assertThrows(UpdateException::class.java) { parseUpdateSha256("") }
        assertThrows(UpdateException::class.java) { parseUpdateSha256("sha512:" + "a".repeat(128)) }
    }

    private fun asset(
        name: String,
        url: String = "https://github.com/dlwlrmax/cliuwu-android/releases/download/v0.1.1/$name",
        sizeBytes: Long = 1000,
        digest: String? = null,
    ) = ReleaseAsset(name = name, downloadUrl = url, sizeBytes = sizeBytes, digest = digest)
}
