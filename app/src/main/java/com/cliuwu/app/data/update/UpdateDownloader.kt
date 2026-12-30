package com.cliuwu.app.data.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class UpdateDownloader(
    private val httpClient: OkHttpClient,
    private val maxBytes: Long = MAX_UPDATE_BYTES,
    private val urlValidator: (String) -> String = ::validateUpdateAssetUrl,
    private val redirectValidator: (String) -> String = ::validateUpdateRedirectUrl,
    private val maxChecksumBytes: Int = MAX_CHECKSUM_BYTES,
) {
    suspend fun download(
        update: AvailableUpdate,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val expectedSha256 = update.sha256 ?: update.checksumUrl?.let { fetchChecksum(it) }
            ?: throw UpdateException("Bản cập nhật thiếu checksum SHA-256")
        val downloadUrl = urlValidator(update.downloadUrl)
        val parent = target.parentFile ?: throw UpdateException("Đường dẫn cập nhật không hợp lệ")
        if (!parent.exists() && !parent.mkdirs()) {
            throw UpdateException("Không tạo được thư mục cập nhật")
        }
        val part = File(parent, "${target.name}.part")
        part.delete()
        try {
            val request = Request.Builder().url(downloadUrl).get().build()
            withValidatedGet(httpClient, request, redirectValidator) { response ->
                if (!response.isSuccessful) {
                    throw UpdateException("Tải bản cập nhật thất bại (HTTP ${response.code})")
                }
                val body = response.body ?: throw UpdateException("Bản cập nhật rỗng")
                val contentLength = body.contentLength()
                if (contentLength > maxBytes) {
                    throw UpdateException("APK cập nhật vượt quá dung lượng cho phép")
                }
                val total = if (contentLength > 0L) contentLength else update.sizeBytes
                part.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            if (downloaded > maxBytes) {
                                throw UpdateException("APK cập nhật vượt quá dung lượng cho phép")
                            }
                            output.write(buffer, 0, read)
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            val actualSha256 = sha256Hex(part)
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                throw UpdateException("Checksum APK cập nhật không khớp")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            target
        } catch (error: CancellationException) {
            part.delete()
            throw error
        } catch (error: UpdateException) {
            part.delete()
            throw error
        } catch (error: IOException) {
            part.delete()
            coroutineContext.ensureActive()
            throw UpdateException("Không tải được bản cập nhật", error)
        } catch (error: RuntimeException) {
            part.delete()
            throw error
        } finally {
            if (part.exists()) part.delete()
        }
    }

    private suspend fun fetchChecksum(checksumUrl: String): String {
        val url = urlValidator(checksumUrl)
        try {
            val payload = executeBoundedGet(
                client = httpClient,
                request = Request.Builder().url(url).get().build(),
                redirectValidator = redirectValidator,
                maxBodyBytes = maxChecksumBytes,
                tooLargeMessage = "Checksum SHA-256 không hợp lệ",
            )
            if (payload.code !in 200..299) {
                throw UpdateException("Không tải được checksum SHA-256")
            }
            val body = payload.body.toString(Charsets.UTF_8)
            val token = body.trim().lineSequence().firstOrNull()?.trim()?.substringBefore(" ")
                ?: throw UpdateException("Checksum SHA-256 không hợp lệ")
            return parseUpdateSha256(token)
        } catch (error: IOException) {
            coroutineContext.ensureActive()
            throw UpdateException("Không tải được checksum SHA-256", error)
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
