package com.cliuwu.app.data.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val UPDATE_REPO = "dlwlrmax/cliuwu-android"
const val DEFAULT_UPDATE_API_URL = "https://api.github.com/repos/$UPDATE_REPO/releases/latest"
const val MAX_UPDATE_BYTES = 300L * 1024 * 1024
private const val UPDATE_DOWNLOAD_PREFIX = "/$UPDATE_REPO/releases/download/"
private val ABI_TOKENS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

data class UpdateVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<UpdateVersion> {
    override fun compareTo(other: UpdateVersion): Int =
        compareValuesBy(this, other, UpdateVersion::major, UpdateVersion::minor, UpdateVersion::patch)

    fun isNewerThan(other: UpdateVersion): Boolean = this > other

    override fun toString(): String = "$major.$minor.$patch"
}

fun parseUpdateVersion(raw: String): UpdateVersion? {
    val match = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(raw.trim()) ?: return null
    return UpdateVersion(
        major = match.groupValues[1].toIntOrNull() ?: return null,
        minor = match.groupValues[2].toIntOrNull() ?: return null,
        patch = match.groupValues[3].toIntOrNull() ?: return null,
    )
}

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val digest: String? = null,
)

data class AvailableUpdate(
    val version: UpdateVersion,
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
    val checksumUrl: String?,
)

sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    data class Available(val update: AvailableUpdate) : UpdateCheck
}

class UpdateException(message: String, cause: Throwable? = null) : Exception(message, cause)

fun parseUpdateSha256(raw: String): String {
    val value = raw.trim().removePrefix("sha256:").trim().lowercase()
    if (!Regex("^[0-9a-f]{64}$").matches(value)) {
        throw UpdateException("Checksum SHA-256 không hợp lệ")
    }
    return value
}

fun validateUpdateAssetUrl(raw: String): String {
    val url = raw.trim().toHttpUrlOrNull()
        ?: throw UpdateException("URL cập nhật không hợp lệ")
    if (!url.isHttps || url.host != "github.com" || url.port != 443 ||
        url.username.isNotEmpty() || url.password.isNotEmpty()
    ) {
        throw UpdateException("URL cập nhật phải là HTTPS từ GitHub")
    }
    val segments = url.pathSegments
    val expectedPrefix = listOf("dlwlrmax", "cliuwu-android", "releases", "download")
    if (!url.encodedPath.startsWith(UPDATE_DOWNLOAD_PREFIX) ||
        segments.size < expectedPrefix.size + 2 ||
        segments.take(expectedPrefix.size) != expectedPrefix ||
        segments.drop(expectedPrefix.size).any { it.isBlank() || it == "." || it == ".." }
    ) {
        throw UpdateException("URL cập nhật không thuộc repo $UPDATE_REPO")
    }
    return url.toString()
}

fun validateUpdateRedirectUrl(raw: String): String {
    val url = raw.trim().toHttpUrlOrNull()
        ?: throw UpdateException("URL chuyển hướng cập nhật không hợp lệ")
    val host = url.host.lowercase()
    val allowedHost = host == "github.com" ||
        host == "api.github.com" ||
        host.endsWith(".githubusercontent.com")
    if (!url.isHttps || url.port != 443 ||
        url.username.isNotEmpty() || url.password.isNotEmpty() || !allowedHost
    ) {
        throw UpdateException("URL chuyển hướng cập nhật không được phép")
    }
    return url.toString()
}

fun selectUpdateAsset(
    assets: List<ReleaseAsset>,
    supportedAbis: List<String>,
): ReleaseAsset {
    val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
    if (apkAssets.isEmpty()) {
        throw UpdateException("Bản phát hành không có APK cập nhật")
    }
    val selected = supportedAbis
        .asSequence()
        .mapNotNull { abi -> apkAssets.firstOrNull { nameHasToken(it.name, abi) } }
        .firstOrNull()
        ?: apkAssets.firstOrNull { nameHasToken(it.name, "universal") }
        ?: apkAssets.firstOrNull { asset -> ABI_TOKENS.none { nameHasToken(asset.name, it) } }
        ?: throw UpdateException("Bản phát hành không có APK cho kiến trúc thiết bị này")
    if (selected.sizeBytes <= 0L || selected.sizeBytes > MAX_UPDATE_BYTES) {
        throw UpdateException("Kích thước APK cập nhật không hợp lệ")
    }
    validateUpdateAssetUrl(selected.downloadUrl)
    return selected
}

private fun nameHasToken(name: String, token: String): Boolean =
    Regex("(^|[-_.])${Regex.escape(token)}($|[-.])", RegexOption.IGNORE_CASE)
        .containsMatchIn(name)
