package com.cliuwu.app.data.account

import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.LibraryRepository

class AppStremioSyncTarget(
    private val addons: AddonRepository,
    private val library: LibraryRepository,
) : StremioSyncTarget {
    override suspend fun existingAddonUrls(): Set<String> =
        addons.getAll().map { it.baseUrl }.toSet()

    override suspend fun installAddon(url: String) {
        addons.install(url)
    }

    override suspend fun setAddonEnabled(url: String, enabled: Boolean) {
        addons.setEnabled(url, enabled)
    }

    override suspend fun importFavorite(item: StremioLibraryItem) {
        library.importRemoteFavorite(item)
    }

    override suspend fun importProgress(item: StremioLibraryItem) {
        library.importRemoteProgress(item)
    }
}
