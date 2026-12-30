package com.cliuwu.app.data.update

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUpdaterInstrumentedTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun fileProviderExposesOnlyUpdateCacheFiles() {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val nested = File(updatesDir, "nested/test.apk").apply {
            parentFile?.mkdirs()
            writeText("apk")
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            nested.canonicalFile,
        )
        assertEquals("content", uri.scheme)

        val outside = File(context.cacheDir, "outside.apk").apply { writeText("apk") }
        assertThrows(IllegalArgumentException::class.java) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outside.canonicalFile,
            )
        }
    }

    @Test
    fun installerRejectsFileOutsideUpdatesDirectory() {
        val updater = AppUpdater(
            context = context,
            httpClient = OkHttpClient(),
            currentVersionName = "0.1.0",
            supportedAbis = listOf("arm64-v8a"),
        )
        val outside = File(context.cacheDir, "outside-install.apk").apply { writeText("apk") }
        assertThrows(UpdateException::class.java) {
            updater.install(outside)
        }
    }
}
