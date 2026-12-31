package com.cliuwu.app

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.room.Room
import com.cliuwu.app.data.account.AppStremioSyncTarget
import com.cliuwu.app.data.account.StremioAccountClient
import com.cliuwu.app.data.account.StremioSyncRepository
import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.addon.AddonUrl
import com.cliuwu.app.data.addon.DefaultAddons
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.CliuwuDatabase
import com.cliuwu.app.data.local.PreferenceResumeStore
import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.DefaultAddonSeeder
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.data.update.AppUpdater
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    val stremioAccountClient = StremioAccountClient(httpClient)
    val stremioSyncRepository = StremioSyncRepository(stremioAccountClient)
    val stremioSyncTarget = AppStremioSyncTarget(addonRepository, libraryRepository)

    init {
        applicationScope.launch {
            try {
                val raw = appContext.resources.openRawResource(R.raw.default_addons)
                    .bufferedReader()
                    .use { it.readText() }
                val parsed = DefaultAddons.parseResult(raw)
                parsed.error?.let { Log.w("Cliwu", "Default addons config invalid", it) }
                if (parsed.invalidEntries > 0) {
                    Log.w("Cliwu", "Default addons ignored ${parsed.invalidEntries} invalid entries")
                }
                if (parsed.error != null) return@launch
                DefaultAddonSeeder(
                    install = { addonRepository.install(it) },
                    isSeeded = { preferences.defaultAddonsSeeded.first() },
                    hasExistingAddons = { addonRepository.getAll().isNotEmpty() },
                    hasPriorSeedState = {
                        preferences.defaultAddonProcessed.first().isNotEmpty() ||
                            preferences.defaultAddonFailureAttempts.first().isNotEmpty()
                    },
                    processed = { preferences.defaultAddonProcessed.first() },
                    markProcessed = { preferences.markDefaultAddonProcessed(it) },
                    getAttempts = { preferences.defaultAddonFailureAttempts.first()[it] ?: 0 },
                    setAttempts = { url, attempts ->
                        preferences.setDefaultAddonFailureAttempts(url, attempts)
                    },
                    onFailure = { url, error ->
                        Log.w(
                            "Cliwu",
                            "Default addon install failed: ${AddonUrl.redact(url)} " +
                                "(${error::class.simpleName})",
                        )
                    },
                    markSeeded = { preferences.setDefaultAddonsSeeded(true) },
                ).seed(parsed.urls)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w("Cliwu", "Default addon seeding failed (${error::class.simpleName})")
            }
        }
    }
}
