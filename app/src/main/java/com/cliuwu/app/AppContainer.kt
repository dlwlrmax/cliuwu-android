package com.cliuwu.app

import android.content.Context
import android.os.Build
import androidx.room.Room
import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.CliuwuDatabase
import com.cliuwu.app.data.local.PreferenceResumeStore
import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.data.update.AppUpdater
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = Room.databaseBuilder(
        appContext,
        CliuwuDatabase::class.java,
        "cliuwu.db",
    )
        .addMigrations(CliuwuDatabase.MIGRATION_1_2)
        .build()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    private val updateHttpClient = httpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    val addonClient = AddonClient(httpClient)
    val addonRepository = AddonRepository(addonClient, database.addonDao())
    val catalogRepository = CatalogRepository(addonClient) { addonRepository.getAll() }
    val preferences = AppPreferences(appContext)
    val appUpdater = AppUpdater(
        context = appContext,
        httpClient = updateHttpClient,
        currentVersionName = BuildConfig.VERSION_NAME,
        supportedAbis = Build.SUPPORTED_ABIS.toList(),
    )

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val resumeStore = PreferenceResumeStore(preferences, applicationScope)
    val libraryRepository = LibraryRepository(database.libraryDao(), applicationScope)
}
