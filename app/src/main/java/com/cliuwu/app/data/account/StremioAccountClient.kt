package com.cliuwu.app.data.account

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

data class StremioSession(
    val authKey: String,
    val email: String?,
    val displayName: String?,
)

data class StremioAddon(
    val url: String,
    val enabled: Boolean,
)

data class StremioLibraryItem(
    val id: String,
    val name: String,
    val type: String,
    val posterUrl: String?,
    val videoId: String?,
    val positionMs: Long,
    val durationMs: Long,
    val timesWatched: Int,
    val flaggedWatched: Boolean,
    val lastModifiedMs: Long?,
    val removed: Boolean,
)

class StremioAccountException(message: String, cause: Throwable? = null) : Exception(message, cause)

class StremioAccountClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val baseUrl: String = "https://api.strem.io",
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun login(email: String, password: String): StremioSession {
        val body = buildJsonObject {
            put("type", "Login")
            put("email", email.trim())
            put("password", password)
            put("facebook", false)
        }
        return post("/api/login", body) { parseSession(it) }
    }

    suspend fun loginWithToken(authKey: String): StremioSession {
        val body = buildJsonObject {
            put("type", "LoginWithToken")
            put("token", authKey.trim())
        }
        return post("/api/loginWithToken", body) { parseSession(it) }
    }

    suspend fun fetchAddons(authKey: String): List<StremioAddon> {
        val body = buildJsonObject {
            put("type", "AddonCollectionGet")
            put("authKey", authKey)
            put("update", true)
        }
        return post("/api/addonCollectionGet", body) { parseAddons(it) }
    }

    suspend fun fetchLibrary(authKey: String): List<StremioLibraryItem> {
        val body = buildJsonObject {
            put("type", "DatastoreGet")
            put("authKey", authKey)
            put("collection", "libraryItem")
            put("all", true)
        }
        return post("/api/datastoreGet", body) { parseLibrary(it) }
    }

    private suspend fun <T> post(
        path: String,
        body: JsonObject,
        parse: (JsonElement) -> T,
    ): T {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val responseBody = readBody(request)
        val root = try {
            json.parseToJsonElement(responseBody) as? JsonObject
                ?: throw StremioAccountException("Phản hồi Stremio không hợp lệ")
        } catch (error: StremioAccountException) {
            throw error
        } catch (error: Exception) {
            throw StremioAccountException("Không đọc được phản hồi Stremio", error)
        }
        root["error"]?.takeUnless { it is JsonNull }?.let { error ->
            val message = when (error) {
                is JsonObject -> error["message"]?.stringOrNull()
                is JsonPrimitive -> error.contentOrNull
                else -> null
            }
            throw StremioAccountException(message?.takeIf { it.isNotBlank() } ?: "Stremio API báo lỗi")
        }
        val result = root["result"]?.takeUnless { it is JsonNull }
            ?: throw StremioAccountException("Stremio API thiếu kết quả")
        return parse(result)
    }

    private suspend fun readBody(request: Request): String = suspendCancellableCoroutine { continuation ->
        val call = httpClient.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(StremioAccountException("Không kết nối được Stremio", e))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(
                                    StremioAccountException("Stremio API trả về lỗi ${res.code}"),
                                )
                            }
                            return@use
                        }
                        val declared = res.body?.contentLength() ?: -1L
                        if (declared > MAX_RESPONSE_BYTES) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(
                                    StremioAccountException("Phản hồi Stremio quá lớn"),
                                )
                            }
                            return@use
                        }
                        val bytes = res.body?.byteStream()?.use { input ->
                            input.readNBytes(MAX_RESPONSE_BYTES + 1)
                        } ?: ByteArray(0)
                        if (bytes.size > MAX_RESPONSE_BYTES) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(
                                    StremioAccountException("Phản hồi Stremio quá lớn"),
                                )
                            }
                            return@use
                        }
                        val body = bytes.toString(Charsets.UTF_8)
                        if (continuation.isActive) continuation.resume(body)
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            StremioAccountException("Không đọc được phản hồi Stremio", error),
                        )
                    }
                }
            }
        })
    }

    private fun parseSession(element: JsonElement): StremioSession {
        val result = element as? JsonObject
            ?: throw StremioAccountException("Phản hồi đăng nhập không hợp lệ")
        val authKey = result["authKey"]?.stringOrNull()?.takeIf { it.isNotBlank() }
            ?: throw StremioAccountException("Đăng nhập không trả về auth key")
        val user = result["user"] as? JsonObject
        val email = user?.get("email")?.stringOrNull()?.takeIf { it.isNotBlank() }
        val name = user?.get("fullname")?.stringOrNull()
            ?: user?.get("name")?.stringOrNull()
        return StremioSession(authKey = authKey, email = email, displayName = name)
    }

    private fun parseAddons(element: JsonElement): List<StremioAddon> {
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> element["addons"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val url = item["transportUrl"]?.stringOrNull()
                ?: item["url"]?.stringOrNull()
                ?: return@mapNotNull null
            if (url.isBlank()) return@mapNotNull null
            val flags = item["flags"] as? JsonObject
            val disabled = flags?.get("disabled")?.booleanValue() ?: false
            StremioAddon(url = url, enabled = !disabled)
        }
    }

    private fun parseLibrary(element: JsonElement): List<StremioLibraryItem> {
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["items"] ?: element["library"]) as? JsonArray
            else -> null
        } ?: return emptyList()
        return array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item["_id"]?.stringOrNull() ?: item["id"]?.stringOrNull()
            val name = item["name"]?.stringOrNull() ?: return@mapNotNull null
            val type = item["type"]?.stringOrNull() ?: return@mapNotNull null
            if (id.isNullOrBlank()) return@mapNotNull null
            val state = item["state"] as? JsonObject
            val timeOffset = state?.get("timeOffset")?.longValue() ?: 0L
            val duration = state?.get("duration")?.longValue() ?: 0L
            val removed = item["removed"]?.booleanValue() ?: false
            StremioLibraryItem(
                id = id,
                name = name,
                type = type,
                posterUrl = item["poster"]?.stringOrNull()?.takeIf { it.isNotBlank() },
                videoId = state?.get("video_id")?.stringOrNull()?.takeIf { it.isNotBlank() },
                positionMs = timeOffset.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                timesWatched = state?.get("timesWatched")?.intValue() ?: 0,
                flaggedWatched = state?.get("flaggedWatched")?.booleanValue() ?: false,
                lastModifiedMs = parseTimestamp(item["_mtime"]),
                removed = removed,
            )
        }
    }

    private fun JsonElement.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement.booleanValue(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull
    private fun JsonElement.longValue(): Long? =
        (this as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
    private fun JsonElement.intValue(): Int? = longValue()?.toInt()

    private fun parseTimestamp(element: JsonElement?): Long? {
        val primitive = element as? JsonPrimitive ?: return null
        val raw = primitive.contentOrNull?.trim().orEmpty()
        if (raw.isBlank()) return null
        raw.toLongOrNull()?.let { numeric ->
            return if (numeric in 1_000_000_000L..9_999_999_999L) numeric * 1000L else numeric
        }
        return runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
    }

    private companion object {
        const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
    }
}
