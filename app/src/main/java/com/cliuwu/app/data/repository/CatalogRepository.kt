package com.cliuwu.app.data.repository

import com.cliuwu.app.data.addon.AddonClient
import com.cliuwu.app.data.addon.AddonException
import com.cliuwu.app.data.addon.CatalogDef
import com.cliuwu.app.data.addon.ExtraProp
import com.cliuwu.app.data.addon.MetaDetail
import com.cliuwu.app.data.addon.MetaPreview
import com.cliuwu.app.data.addon.Subtitle
import com.cliuwu.app.data.catalog.StreamOption
import com.cliuwu.app.data.catalog.toOption
import kotlinx.coroutines.CancellationException

class NoAddonSourceException(message: String = "No enabled addon supports this request") : Exception(message)

class CatalogUnavailableException(val errors: List<String>) :
    Exception("Không tải được catalog: ${errors.first()}")

data class CatalogSource(
    val addon: InstalledAddon,
    val catalog: CatalogDef,
)

data class CatalogRow(
    val source: CatalogSource,
    val items: List<MetaPreview>,
)

data class MediaDetail(
    val addonName: String,
    val addonBaseUrl: String,
    val meta: MetaDetail,
)

data class SubtitleOption(
    val addonName: String,
    val subtitle: Subtitle,
)

data class StreamsResult(
    val streams: List<StreamOption>,
    val errors: List<String>,
)

data class SubtitlesResult(
    val subtitles: List<SubtitleOption>,
    val errors: List<String>,
)

class CatalogRepository(
    private val client: AddonClient,
    private val loadAddons: suspend () -> List<InstalledAddon>,
) {

    suspend fun catalogSources(): List<CatalogSource> =
        enabledAddons().flatMap { addon ->
            addon.manifest.catalogs.map { catalog -> CatalogSource(addon, catalog) }
        }

    suspend fun homeRows(maxRows: Int = 6, perRow: Int = 12): List<CatalogRow> {
        val sources = catalogSources()
            .filter { source -> source.catalog.acceptsExtras(emptySet()) }
            .take(maxRows)
        val rows = mutableListOf<CatalogRow>()
        val errors = mutableListOf<String>()
        var succeeded = 0
        for (source in sources) {
            try {
                val items = client.fetchCatalog(
                    addonUrl = source.addon.baseUrl,
                    type = source.catalog.type,
                    catalogId = source.catalog.id,
                ).take(perRow)
                succeeded++
                if (items.isNotEmpty()) rows += CatalogRow(source, items)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errors += describeError(source.addon, error)
            }
        }
        if (succeeded == 0 && errors.isNotEmpty()) throw CatalogUnavailableException(errors)
        return rows
    }

    suspend fun browse(
        type: String,
        genre: String? = null,
        limit: Int? = null,
    ): List<MetaPreview> {
        val sources = catalogSources().filter { source ->
            source.catalog.type == type && if (genre != null) {
                source.catalog.extra.any { it.name == "genre" } &&
                    source.catalog.acceptsExtras(setOf("genre"))
            } else {
                source.catalog.acceptsExtras(emptySet())
            }
        }
        val seen = LinkedHashMap<Pair<String, String>, MetaPreview>()
        val errors = mutableListOf<String>()
        var succeeded = 0
        for (source in sources) {
            val extra = if (genre != null) mapOf("genre" to genre) else emptyMap()
            try {
                val items = client.fetchCatalog(
                    addonUrl = source.addon.baseUrl,
                    type = source.catalog.type,
                    catalogId = source.catalog.id,
                    extra = extra,
                )
                succeeded++
                for (item in items) {
                    seen.putIfAbsent(item.type to item.id, item)
                    if (limit != null && seen.size >= limit) return seen.values.toList()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errors += describeError(source.addon, error)
            }
        }
        if (succeeded == 0 && errors.isNotEmpty()) throw CatalogUnavailableException(errors)
        return seen.values.toList()
    }

    suspend fun search(query: String, type: String): List<MetaPreview> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val sources = catalogSources().filter { source ->
            source.catalog.type == type &&
                source.catalog.extra.any { it.name == "search" } &&
                source.catalog.acceptsExtras(setOf("search"))
        }
        val seen = LinkedHashMap<Pair<String, String>, MetaPreview>()
        val errors = mutableListOf<String>()
        var succeeded = 0
        for (source in sources) {
            try {
                val items = client.fetchCatalog(
                    addonUrl = source.addon.baseUrl,
                    type = source.catalog.type,
                    catalogId = source.catalog.id,
                    extra = mapOf("search" to term),
                )
                succeeded++
                for (item in items) {
                    seen.putIfAbsent(item.type to item.id, item)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errors += describeError(source.addon, error)
            }
        }
        if (succeeded == 0 && errors.isNotEmpty()) throw CatalogUnavailableException(errors)
        return seen.values.toList()
    }

    suspend fun genres(type: String): List<String> {
        val result = LinkedHashSet<String>()
        catalogSources()
            .filter { it.catalog.type == type }
            .flatMap { it.catalog.extra }
            .filter { it.name == "genre" }
            .flatMap { it.options }
            .forEach(result::add)
        return result.toList()
    }

    suspend fun fetchMeta(type: String, id: String): MediaDetail {
        val candidates = enabledAddons().filter { it.manifest.supports("meta", type, id) }
        for (addon in candidates) {
            try {
                val meta = client.fetchMeta(addon.baseUrl, type, id)
                return MediaDetail(
                    addonName = addon.displayName,
                    addonBaseUrl = addon.baseUrl,
                    meta = meta,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Try the next supporting meta addon.
            }
        }
        throw NoAddonSourceException("No addon could provide metadata for $type/$id")
    }

    suspend fun fetchStreams(type: String, videoId: String): StreamsResult {
        val streams = mutableListOf<StreamOption>()
        val errors = mutableListOf<String>()

        for (addon in enabledAddons()) {
            if (!addon.manifest.supports("stream", type, videoId)) continue
            try {
                val fetched = client.fetchStreams(addon.baseUrl, type, videoId)
                fetched.forEachIndexed { index, stream ->
                    streams += stream.toOption(addon.displayName, index)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errors += describeError(addon, error)
            }
        }

        return StreamsResult(
            streams = streams,
            errors = errors,
        )
    }

    suspend fun fetchSubtitles(type: String, videoId: String, option: StreamOption): SubtitlesResult {
        val subtitles = LinkedHashMap<Pair<String, String>, SubtitleOption>()
        option.stream.subtitles.forEach { subtitle ->
            subtitles.putIfAbsent(subtitle.url to subtitle.lang, SubtitleOption(option.addonName, subtitle))
        }
        val errors = mutableListOf<String>()
        val hash = option.stream.behaviorHints.videoHash?.takeIf { it.isNotBlank() }
        val subtitleId = hash ?: videoId
        val extra = linkedMapOf("videoID" to videoId).apply {
            option.stream.behaviorHints.videoSize?.takeIf { it > 0 }?.let { put("videoSize", it.toString()) }
        }

        for (addon in enabledAddons()) {
            if (!addon.manifest.supports("subtitles", type, videoId)) continue
            try {
                val fetched = client.fetchSubtitles(
                    addonUrl = addon.baseUrl,
                    type = type,
                    id = subtitleId,
                    extra = extra,
                )
                fetched.forEach { subtitle ->
                    subtitles.putIfAbsent(
                        subtitle.url to subtitle.lang,
                        SubtitleOption(addon.displayName, subtitle),
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                errors += describeError(addon, error)
            }
        }

        return SubtitlesResult(subtitles = subtitles.values.toList(), errors = errors)
    }

    private suspend fun enabledAddons(): List<InstalledAddon> =
        loadAddons().filter { it.enabled }.sortedBy { it.position }

    private fun describeError(addon: InstalledAddon, error: Exception): String {
        val detail = when (error) {
            is AddonException -> error.message
            else -> error.javaClass.simpleName
        }.orEmpty()
        return "${addon.displayName}: $detail"
    }
}
