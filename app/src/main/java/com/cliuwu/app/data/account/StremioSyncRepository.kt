package com.cliuwu.app.data.account

import com.cliuwu.app.data.addon.AddonUrl

data class SyncSummary(
    val succeeded: Int,
    val skipped: Int,
    val failed: Int,
)

interface StremioSyncTarget {
    suspend fun existingAddonUrls(): Set<String>
    suspend fun installAddon(url: String)
    suspend fun setAddonEnabled(url: String, enabled: Boolean)
    suspend fun importFavorite(item: StremioLibraryItem)
    suspend fun importProgress(item: StremioLibraryItem)
}

class StremioSyncRepository(
    private val client: StremioAccountClient,
) {
    suspend fun syncAddons(authKey: String, target: StremioSyncTarget): SyncSummary {
        val remote = client.fetchAddons(authKey)
        val existing = target.existingAddonUrls().toMutableSet()
        var succeeded = 0
        var skipped = 0
        var failed = 0
        for (addon in remote) {
            val normalized = try {
                AddonUrl.normalize(addon.url)
            } catch (_: Exception) {
                failed++
                continue
            }
            if (normalized in existing) {
                try {
                    if (!addon.enabled) target.setAddonEnabled(normalized, false)
                    skipped++
                } catch (_: Exception) {
                    failed++
                }
                continue
            }
            try {
                target.installAddon(normalized)
                if (!addon.enabled) target.setAddonEnabled(normalized, false)
                existing += normalized
                succeeded++
            } catch (_: Exception) {
                failed++
            }
        }
        return SyncSummary(succeeded = succeeded, skipped = skipped, failed = failed)
    }

    suspend fun syncLibrary(authKey: String, target: StremioSyncTarget): SyncSummary {
        val items = client.fetchLibrary(authKey).filterNot { it.removed }
        var succeeded = 0
        var skipped = 0
        var failed = 0
        for (item in items) {
            try {
                target.importFavorite(item)
                if (item.videoId != null && (item.flaggedWatched || (item.positionMs > 0L && item.durationMs > 0L))) {
                    target.importProgress(item)
                }
                succeeded++
            } catch (_: Exception) {
                failed++
            }
        }
        return SyncSummary(succeeded = succeeded, skipped = skipped, failed = failed)
    }
}
