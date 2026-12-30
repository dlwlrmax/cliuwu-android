package com.cliuwu.app.data.update

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class GitHubUpdateClient(
    private val httpClient: OkHttpClient,
    private val apiUrl: String = DEFAULT_UPDATE_API_URL,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val redirectValidator: (String) -> String = ::validateUpdateRedirectUrl,
    private val maxReleaseJsonBytes: Int = MAX_RELEASE_JSON_BYTES,
) {
    suspend fun checkForUpdate(
        currentVersionName: String,
        supportedAbis: List<String>,
    ): UpdateCheck {
        val currentVersion = parseUpdateVersion(currentVersionName)
            ?: throw UpdateException("Phiên bản ứng dụng không hợp lệ")
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "cliuwu-android $currentVersionName")
            .get()
            .build()
        val payload = try {
            withContext(Dispatchers.IO) {
                executeBoundedGet(
                    client = httpClient,
                    request = request,
                    redirectValidator = redirectValidator,
                    maxBodyBytes = maxReleaseJsonBytes,
                    tooLargeMessage = "Thông tin bản phát hành quá lớn",
                )
            }
        } catch (error: IOException) {
            throw UpdateException("Không kết nối được GitHub", error)
        }
        if (payload.code == 404) return UpdateCheck.UpToDate
        if (payload.code !in 200..299) {
            throw UpdateException("GitHub trả về HTTP ${payload.code}")
        }

        val release = try {
            json.decodeFromString(
                GitHubReleaseDto.serializer(),
                payload.body.toString(Charsets.UTF_8),
            )
        } catch (error: SerializationException) {
            throw UpdateException("Không đọc được thông tin bản phát hành", error)
        }

        if (release.draft || release.prerelease) {
            return UpdateCheck.UpToDate
        }
        val version = parseUpdateVersion(release.tagName)
            ?: throw UpdateException("Tag bản phát hành không hợp lệ")
        if (!version.isNewerThan(currentVersion)) {
            return UpdateCheck.UpToDate
        }
        val assets = release.assets.map { asset ->
            ReleaseAsset(
                name = asset.name,
                downloadUrl = asset.browserDownloadUrl,
                sizeBytes = asset.size,
                digest = asset.digest,
            )
        }
        val selected = selectUpdateAsset(assets, supportedAbis)
        val sha256 = selected.digest?.takeIf { it.isNotBlank() }?.let(::parseUpdateSha256)
        val checksumUrl = if (sha256 == null) {
            assets.firstOrNull { it.name == "${selected.name}.sha256" }
                ?.let { validateUpdateAssetUrl(it.downloadUrl) }
                ?: throw UpdateException("Bản phát hành thiếu checksum SHA-256")
        } else {
            null
        }

        return UpdateCheck.Available(
            AvailableUpdate(
                version = version,
                versionName = version.toString(),
                tagName = release.tagName,
                releaseNotes = release.body.orEmpty(),
                releasePageUrl = release.htmlUrl.orEmpty(),
                assetName = selected.name,
                downloadUrl = validateUpdateAssetUrl(selected.downloadUrl),
                sizeBytes = selected.sizeBytes,
                sha256 = sha256,
                checksumUrl = checksumUrl,
            ),
        )
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String,
        val body: String? = null,
        @SerialName("html_url") val htmlUrl: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
        val size: Long = 0L,
        val digest: String? = null,
    )
}
