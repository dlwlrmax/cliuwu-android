package com.cliuwu.app.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import okhttp3.OkHttpClient

class AppUpdater(
    private val context: Context,
    httpClient: OkHttpClient,
    private val currentVersionName: String,
    private val supportedAbis: List<String>,
) {
    private val client = GitHubUpdateClient(httpClient)
    private val downloader = UpdateDownloader(httpClient)
    private val updatesDir = File(context.cacheDir, "updates")

    val currentVersion: String get() = currentVersionName

    suspend fun checkForUpdate(): UpdateCheck =
        client.checkForUpdate(currentVersionName, supportedAbis)

    suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File {
        val target = File(updatesDir, "cliuwu-${update.version}.apk")
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            throw UpdateException("Không tạo được thư mục cập nhật")
        }
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file != target) file.delete()
        }
        return downloader.download(update, target, onProgress)
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (error: ActivityNotFoundException) {
            throw UpdateException("Thiết bị không có màn hình cài đặt nguồn không rõ", error)
        } catch (error: SecurityException) {
            throw UpdateException("Không mở được cài đặt nguồn không rõ", error)
        }
    }

    fun install(apkFile: File) {
        val canonical = apkFile.canonicalFile
        if (canonical.parentFile != updatesDir.canonicalFile || !canonical.isFile) {
            throw UpdateException("Tệp cập nhật không hợp lệ")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", canonical)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
