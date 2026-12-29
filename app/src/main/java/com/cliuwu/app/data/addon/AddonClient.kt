package com.cliuwu.app.data.addon

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

class AddonClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = AddonJson.instance,
) {

    suspend fun fetchManifest(addonUrl: String): AddonManifest {
        val url = AddonUrl.manifestUrl(addonUrl)
        return request(url) { body ->
            json.decodeFromString(AddonManifest.serializer(), body)
        }
    }

    suspend fun fetchCatalog(
        addonUrl: String,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap(),
    ): List<MetaPreview> {
        val url = AddonUrl.resourceUrl(addonUrl, "catalog", type, catalogId, extra)
        return request(url) { body ->
            decodeList(
                root = json.parseToJsonElement(body),
                field = "metas",
                serializer = MetaPreview.serializer(),
            )
        }
    }

    suspend fun fetchMeta(
        addonUrl: String,
        type: String,
        id: String,
    ): MetaDetail {
        val url = AddonUrl.resourceUrl(addonUrl, "meta", type, id)
        return request(url) { body ->
            val root = json.parseToJsonElement(body)
            val meta = (root as? JsonObject)?.get("meta")
            val element = meta?.takeUnless { it is JsonNull } ?: root
            json.decodeFromJsonElement(MetaDetail.serializer(), element)
        }
    }

    suspend fun fetchStreams(
        addonUrl: String,
        type: String,
        videoId: String,
    ): List<Stream> {
        val url = AddonUrl.resourceUrl(addonUrl, "stream", type, videoId)
        return request(url) { body ->
            decodeList(
                root = json.parseToJsonElement(body),
                field = "streams",
                serializer = Stream.serializer(),
            )
        }
    }

    suspend fun fetchSubtitles(
        addonUrl: String,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): List<Subtitle> {
        val url = AddonUrl.resourceUrl(addonUrl, "subtitles", type, id, extra)
        return request(url) { body ->
            decodeList(
                root = json.parseToJsonElement(body),
                field = "subtitles",
                serializer = Subtitle.serializer(),
            )
        }
    }

    private fun <T> decodeList(
        root: JsonElement,
        field: String,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): List<T> {
        val element = when (root) {
            is JsonArray -> root
            is JsonObject -> root[field]?.takeUnless { it is JsonNull } ?: JsonArray(emptyList())
            else -> throw SerializationException("Expected JSON object or array")
        }
        return json.decodeFromJsonElement(ListSerializer(serializer), element)
    }

    private suspend fun <T> request(url: String, parse: (String) -> T): T =
        withContext(Dispatchers.IO) {
            val displayUrl = AddonUrl.redact(url)
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()
            val body = try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw AddonException.HttpError(response.code, displayUrl)
                    }
                    response.body?.string().orEmpty()
                }
            } catch (error: AddonException) {
                throw error
            } catch (error: IOException) {
                throw AddonException.NetworkError(displayUrl, error)
            }
            try {
                parse(body)
            } catch (error: AddonException) {
                throw error
            } catch (error: Exception) {
                throw AddonException.ParseError(displayUrl, error)
            }
        }
}
