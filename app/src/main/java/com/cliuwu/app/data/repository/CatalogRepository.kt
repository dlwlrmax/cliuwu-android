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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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
        val outcomes = coroutineScope {
            sources.map { source ->
                async {
                    val outcome = outcome({
                        client.fetchCatalog(
                            addonUrl = source.addon.baseUrl,
                            type = source.catalog.type,
                            catalogId = source.catalog.id,
                        ).take(perRow)
                    }) { describeError(source.addon, it) }
                    source to outcome
                }
            }.awaitAll()
        }
        val rows = mutableListOf<CatalogRow>()
        val errors = mutableListOf<String>()
        var succeeded = 0
        for ((source, outcome) in outcomes) {
            when (outcome) {
                is SourceOutcome.Success -> {
                    succeeded++
                    if (outcome.value.isNotEmpty()) rows += CatalogRow(source, outcome.value)
                }
                is SourceOutcome.Failure -> errors += outcome.message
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
        return coroutineScope {
            val jobs = sources.map { source ->
                async {
                    val extra = if (genre != null) mapOf("genre" to genre) else emptyMap()
                    outcome({
                        client.fetchCatalog(
                            addonUrl = source.addon.baseUrl,
                            type = source.catalog.type,
                            catalogId = source.catalog.id,
                            extra = extra,
                        )
                    }) { describeError(source.addon, it) }
                }
            }
            try {
                val seen = LinkedHashMap<Pair<String, String>, MetaPreview>()
                val errors = mutableListOf<String>()
                var succeeded = 0
                for (job in jobs) {
                    when (val result = job.await()) {
                        is SourceOutcome.Success -> {
                            succeeded++
                            for (item in result.value) {
                                seen.putIfAbsent(item.type to item.id, item)
                                if (limit != null && seen.size >= limit) {
                                    return@coroutineScope seen.values.toList()
                                }
                            }
                        }
                        is SourceOutcome.Failure -> errors += result.message
                    }
                }
                if (succeeded == 0 && errors.isNotEmpty()) {
                    throw CatalogUnavailableException(errors)
                }
                seen.values.toList()
            } finally {
                jobs.forEach { it.cancel() }
            }
        }
    }

    suspend fun search(query: String, type: String): List<MetaPreview> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val sources = catalogSources().filter { source ->
            source.catalog.type == type &&
                source.catalog.extra.any { it.name == "search" } &&
                source.catalog.acceptsExtras(setOf("search"))
        }
        val outcomes = coroutineScope {
            sources.map { source ->
                async {
                    outcome({
                        client.fetchCatalog(
                            addonUrl = source.addon.baseUrl,
                            type = source.catalog.type,
                            catalogId = source.catalog.id,
                            extra = mapOf("search" to term),
                        )
                    }) { describeError(source.addon, it) }
                }
            }.awaitAll()
        }
        val seen = LinkedHashMap<Pair<String, String>, MetaPreview>()
        val errors = mutableListOf<String>()
        var succeeded = 0
        for (outcome in outcomes) {
            when (outcome) {
                is SourceOutcome.Success -> {
                    succeeded++
                    for (item in outcome.value) {
                        seen.putIfAbsent(item.type to item.id, item)
                    }
                }
                is SourceOutcome.Failure -> errors += outcome.message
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
        val addons = enabledAddons().filter { it.manifest.supports("stream", type, videoId) }
        val outcomes = coroutineScope {
            addons.map { addon ->
                async {
                    outcome({ client.fetchStreams(addon.baseUrl, type, videoId) }) {
                        describeError(addon, it)
                    }
                }
            }.awaitAll()
        }
        val streams = mutableListOf<StreamOption>()
        val errors = mutableListOf<String>()
        addons.zip(outcomes).forEach { (addon, outcome) ->
            when (outcome) {
                is SourceOutcome.Success -> outcome.value.forEachIndexed { index, stream ->
                    streams += stream.toOption(addon.displayName, index)
                }
                is SourceOutcome.Failure -> errors += outcome.message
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

        val addons = enabledAddons().filter { it.manifest.supports("subtitles", type, videoId) }
        val outcomes = coroutineScope {
            addons.map { addon ->
                async {
                    outcome({
                        client.fetchSubtitles(
                            addonUrl = addon.baseUrl,
                            type = type,
                            id = subtitleId,
                            extra = extra,
                        )
                    }) { describeError(addon, it) }
                }
            }.awaitAll()
        }
        addons.zip(outcomes).forEach { (addon, outcome) ->
            when (outcome) {
                is SourceOutcome.Success -> outcome.value.forEach { subtitle ->
                    subtitles.putIfAbsent(
                        subtitle.url to subtitle.lang,
                        SubtitleOption(addon.displayName, subtitle),
                    )
                }
                is SourceOutcome.Failure -> errors += outcome.message
            }
        }

        return SubtitlesResult(subtitles = subtitles.values.toList(), errors = errors)
    }

    private suspend fun enabledAddons(): List<InstalledAddon> =
        loadAddons().filter { it.enabled }.sortedBy { it.position }

    private suspend fun <T> outcome(
        block: suspend () -> T,
        describe: (Exception) -> String,
    ): SourceOutcome<T> = try {
        SourceOutcome.Success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        SourceOutcome.Failure(describe(error))
    }

    private sealed interface SourceOutcome<out T> {
        data class Success<T>(val value: T) : SourceOutcome<T>
        data class Failure(val message: String) : SourceOutcome<Nothing>
    }

    private fun describeError(addon: InstalledAddon, error: Exception): String {
        val detail = when (error) {
            is AddonException -> error.message
            else -> error.javaClass.simpleName
        }.orEmpty()
        return "${addon.displayName}: $detail"
    }
}
