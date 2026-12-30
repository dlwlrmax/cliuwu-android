package com.cliuwu.app.data.addon

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object AddonJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
        coerceInputValues = true
    }
}

sealed class AddonException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidUrl : AddonException("Invalid addon URL")
    class HttpError(val code: Int, val url: String) : AddonException("HTTP $code for $url")
    class ParseError(val url: String, cause: Throwable) : AddonException("Failed to parse $url", cause)
    class NetworkError(val url: String, cause: Throwable) : AddonException("Network error for $url", cause)
}

@Serializable
data class ManifestBehaviorHints(
    val adult: Boolean = false,
    val p2p: Boolean = false,
    val configurable: Boolean = false,
    val configurationRequired: Boolean = false,
)

@Serializable
data class ExtraProp(
    val name: String,
    val isRequired: Boolean = false,
    val options: List<String> = emptyList(),
    val optionsLimit: Int? = null,
)

@Serializable
data class CatalogDef(
    val type: String,
    val id: String,
    val name: String = "",
    val extra: List<ExtraProp> = emptyList(),
) {
    fun displayName(): String = name.ifBlank { id }

    /** True when every required extra of this catalog is covered by [provided]. */
    fun acceptsExtras(provided: Set<String>): Boolean =
        extra.none { it.isRequired && it.name !in provided }
}

@Serializable(with = ManifestResourceSerializer::class)
data class ManifestResource(
    val name: String,
    val types: List<String>? = null,
    val idPrefixes: List<String>? = null,
)

object ManifestResourceSerializer : KSerializer<ManifestResource> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ManifestResource")

    override fun deserialize(decoder: Decoder): ManifestResource {
        val input = decoder as? JsonDecoder
            ?: throw SerializationException("ManifestResource only supports JSON")
        return when (val element = input.decodeJsonElement()) {
            is JsonPrimitive -> ManifestResource(name = element.content)
            is JsonObject -> ManifestResource(
                name = element.getValue("name").jsonPrimitive.content,
                types = element["types"]?.takeUnless { it is JsonNull }?.jsonArray?.mapNotNull { it.jsonPrimitive.content },
                idPrefixes = element["idPrefixes"]?.takeUnless { it is JsonNull }?.jsonArray?.mapNotNull { it.jsonPrimitive.content },
            )
            else -> throw SerializationException("Invalid manifest resource: $element")
        }
    }

    override fun serialize(encoder: Encoder, value: ManifestResource) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("ManifestResource only supports JSON")
        val element: JsonElement = if (value.types == null && value.idPrefixes == null) {
            JsonPrimitive(value.name)
        } else {
            buildJsonObject {
                put("name", value.name)
                value.types?.let { types ->
                    put("types", buildJsonArray { types.forEach { add(JsonPrimitive(it)) } })
                }
                value.idPrefixes?.let { prefixes ->
                    put("idPrefixes", buildJsonArray { prefixes.forEach { add(JsonPrimitive(it)) } })
                }
            }
        }
        jsonEncoder.encodeJsonElement(element)
    }
}

@Serializable
data class AddonManifest(
    val id: String,
    val version: String = "",
    val name: String,
    val description: String = "",
    val types: List<String> = emptyList(),
    val catalogs: List<CatalogDef> = emptyList(),
    val resources: List<ManifestResource> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
    val background: String? = null,
    val logo: String? = null,
    val contactEmail: String? = null,
    val behaviorHints: ManifestBehaviorHints = ManifestBehaviorHints(),
) {
    fun supports(resourceName: String, type: String? = null, id: String? = null): Boolean {
        val resource = resources.firstOrNull { it.name == resourceName } ?: return false
        if (type != null) {
            val allowedTypes = resource.types ?: types
            if (type !in allowedTypes) return false
        }
        if (id != null && resourceName != "catalog") {
            val prefixes = resource.idPrefixes ?: idPrefixes
            if (prefixes.isNotEmpty() && prefixes.none { id.startsWith(it) }) return false
        }
        return true
    }
}

object FlexibleStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String? {
        val input = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val element = input.decodeJsonElement()) {
            JsonNull -> null
            is JsonPrimitive -> element.content
            else -> element.toString()
        }
    }
}

@Serializable
data class MetaPreview(
    val id: String,
    val type: String,
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val imdbRating: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val runtime: String? = null,
)

@Serializable
data class MetaBehaviorHints(
    val defaultVideoId: String? = null,
    val isLive: Boolean = false,
    val hasScheduledVideos: Boolean = false,
)

@Serializable
data class Video(
    val id: String,
    val title: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val overview: String? = null,
    val thumbnail: String? = null,
    val released: String? = null,
    val runtime: String? = null,
)

@Serializable
data class MetaDetail(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val imdbRating: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val videos: List<Video> = emptyList(),
    val behaviorHints: MetaBehaviorHints = MetaBehaviorHints(),
)

@Serializable
data class ProxyHeaders(
    val request: Map<String, String> = emptyMap(),
    val response: Map<String, String> = emptyMap(),
)

@Serializable
data class StreamBehaviorHints(
    val notWebReady: Boolean = false,
    val proxyHeaders: ProxyHeaders? = null,
    val bingeGroup: String? = null,
    val filename: String? = null,
    val videoSize: Long? = null,
    val videoHash: String? = null,
    val countryWhitelist: List<String> = emptyList(),
)

@Serializable
data class Subtitle(
    val id: String? = null,
    val url: String,
    val lang: String = "und",
    val label: String? = null,
)

@Serializable
data class Stream(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val ytId: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val externalUrl: String? = null,
    val subtitles: List<Subtitle> = emptyList(),
    val sources: List<String> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val behaviorHints: StreamBehaviorHints = StreamBehaviorHints(),
) {
    val playableUrl: String? get() = url?.takeIf { it.isNotBlank() }

    fun requestHeaders(): Map<String, String> {
        val merged = LinkedHashMap<String, Pair<String, String>>()
        headers.forEach { (name, value) ->
            merged[name.lowercase()] = name to value
        }
        behaviorHints.proxyHeaders?.request.orEmpty().forEach { (name, value) ->
            merged[name.lowercase()] = name to value
        }
        return LinkedHashMap<String, String>().apply {
            merged.values.forEach { (name, value) -> put(name, value) }
        }
    }
}

@Serializable
data class CatalogResponse(val metas: List<MetaPreview> = emptyList())

@Serializable
data class MetaResponse(val meta: MetaDetail? = null)

@Serializable
data class StreamResponse(val streams: List<Stream> = emptyList())

@Serializable
data class SubtitlesResponse(val subtitles: List<Subtitle> = emptyList())
