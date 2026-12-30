package com.cliuwu.app.data.addon

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

data class DefaultAddonsParseResult(
    val urls: List<String>,
    val invalidEntries: Int = 0,
    val error: Throwable? = null,
)

object DefaultAddons {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String): List<String> = parseResult(raw).urls

    fun parseResult(raw: String): DefaultAddonsParseResult {
        val root = runCatching { json.parseToJsonElement(raw) }
            .getOrElse { return DefaultAddonsParseResult(emptyList(), error = it) }
        val items = when (root) {
            is JsonArray -> root
            is JsonObject -> root["items"] as? JsonArray
                ?: return DefaultAddonsParseResult(
                    emptyList(),
                    error = IllegalArgumentException("Missing items array"),
                )
            else -> return DefaultAddonsParseResult(
                emptyList(),
                error = IllegalArgumentException("Unsupported default addons root"),
            )
        }
        val normalized = LinkedHashSet<String>()
        var invalid = 0
        for (item in items) {
            val extracted = extractUrl(item)
            if (extracted.disabled) continue
            val value = extracted.url
            val url = runCatching { value?.let { AddonUrl.normalize(it) } }.getOrNull()
            if (url.isNullOrBlank()) {
                invalid++
            } else {
                normalized += url
            }
        }
        return DefaultAddonsParseResult(normalized.toList(), invalidEntries = invalid)
    }

    private data class ExtractedUrl(val url: String?, val disabled: Boolean = false)

    private fun extractUrl(item: Any?): ExtractedUrl = when (item) {
        is JsonPrimitive -> ExtractedUrl(item.takeIf { it.isString }?.content)
        is JsonObject -> {
            val disabled = (item["disabled"] as? JsonPrimitive)?.booleanOrNull == true
            if (disabled) {
                ExtractedUrl(null, disabled = true)
            } else {
                ExtractedUrl((item["url"] as? JsonPrimitive)?.takeIf { it.isString }?.content)
            }
        }
        else -> ExtractedUrl(null)
    }
}
