package com.cliuwu.app.data.repository

import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.addon.AddonJson
import com.cliuwu.app.data.addon.AddonManifest
import com.cliuwu.app.data.addon.AddonUrl
import com.cliuwu.app.data.local.AddonDao
import com.cliuwu.app.data.local.AddonEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class InstalledAddon(
    val baseUrl: String,
    val manifest: AddonManifest,
    val enabled: Boolean,
    val position: Int,
) {
    val displayName: String get() = manifest.name.ifBlank { manifest.id }
}

class AddonRepository(
    private val client: AddonClient,
    private val dao: AddonDao,
) {

    fun observeAddons(): Flow<List<InstalledAddon>> =
        dao.observeAll().map { rows ->
            rows.sortedBy { it.position }.map { it.toInstalledAddon() }
        }

    suspend fun getAll(): List<InstalledAddon> =
        dao.getAll().sortedBy { it.position }.map { it.toInstalledAddon() }

    suspend fun install(addonUrl: String): InstalledAddon {
        val baseUrl = AddonUrl.normalize(addonUrl)
        val manifest = client.fetchManifest(baseUrl)
        val existing = dao.getByUrl(baseUrl)
        if (existing != null) {
            val installed = InstalledAddon(
                baseUrl = baseUrl,
                manifest = manifest,
                enabled = existing.enabled,
                position = existing.position,
            )
            dao.upsert(installed.toEntity())
            return installed
        }
        val candidate = InstalledAddon(
            baseUrl = baseUrl,
            manifest = manifest,
            enabled = true,
            position = 0,
        )
        val saved = dao.insertAtEnd(candidate.toEntity())
        return candidate.copy(position = saved.position)
    }

    suspend fun refresh(baseUrl: String): InstalledAddon {
        val normalized = AddonUrl.normalize(baseUrl)
        val existing = dao.getByUrl(normalized)
            ?: throw IllegalArgumentException("Addon is not installed")
        val manifest = client.fetchManifest(normalized)
        val installed = InstalledAddon(
            baseUrl = normalized,
            manifest = manifest,
            enabled = existing.enabled,
            position = existing.position,
        )
        dao.upsert(installed.toEntity())
        return installed
    }

    suspend fun setEnabled(baseUrl: String, enabled: Boolean) {
        dao.setEnabled(AddonUrl.normalize(baseUrl), enabled)
    }

    suspend fun remove(baseUrl: String) {
        dao.deleteByUrl(AddonUrl.normalize(baseUrl))
    }

    suspend fun move(baseUrl: String, delta: Int) {
        dao.move(AddonUrl.normalize(baseUrl), delta)
    }

    private fun InstalledAddon.toEntity(): AddonEntity = AddonEntity(
        baseUrl = baseUrl,
        manifestId = manifest.id,
        name = manifest.name,
        description = manifest.description,
        version = manifest.version,
        manifestJson = AddonJson.instance.encodeToString(AddonManifest.serializer(), manifest),
        enabled = enabled,
        position = position,
    )

    private fun AddonEntity.toInstalledAddon(): InstalledAddon {
        val manifest = runCatching {
            AddonJson.instance.decodeFromString(AddonManifest.serializer(), manifestJson)
        }.getOrElse {
            AddonManifest(
                id = manifestId,
                name = name.ifBlank { manifestId },
                description = description,
                version = version,
            )
        }
        return InstalledAddon(
            baseUrl = baseUrl,
            manifest = manifest,
            enabled = enabled,
            position = position,
        )
    }
}
