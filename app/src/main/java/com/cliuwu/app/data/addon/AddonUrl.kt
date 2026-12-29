package com.cliuwu.app.data.addon

import java.net.URLEncoder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object AddonUrl {

    private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")

    fun normalize(raw: String): String {
        val parsed = raw.trim().toHttpUrlOrNull() ?: throw AddonException.InvalidUrl()
        if (parsed.query != null || parsed.fragment != null) {
            throw AddonException.InvalidUrl()
        }
        if (parsed.scheme == "http" && parsed.host !in LOCAL_HOSTS) {
            throw AddonException.InvalidUrl()
        }
        val trimmedPath = parsed.encodedPath.trimEnd('/')
        val basePath = if (trimmedPath.endsWith("/manifest.json")) {
            trimmedPath.removeSuffix("/manifest.json")
        } else {
            trimmedPath
        }
        val path = basePath.ifEmpty { "/" }
        val normalized = parsed.newBuilder()
            .encodedPath(path)
            .query(null)
            .fragment(null)
            .build()
        return normalized.toString().trimEnd('/')
    }

    fun redact(url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: return "<invalid addon URL>"
        val defaultPort = if (parsed.scheme == "https") 443 else 80
        val port = if (parsed.port == defaultPort) "" else ":${parsed.port}"
        return "${parsed.scheme}://${parsed.host}$port/…"
    }

    fun manifestUrl(raw: String): String = "${normalize(raw)}/manifest.json"

    fun resourceUrl(
        baseUrl: String,
        resource: String,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): String {
        val base = normalize(baseUrl)
        val extraPart = if (extra.isEmpty()) {
            ""
        } else {
            val encoded = extra.entries.joinToString("&") { (key, value) ->
                "${encodeComponent(key)}=${encodeComponent(value)}"
            }
            "/$encoded"
        }
        return buildString {
            append(base)
            append('/')
            append(encodePathSegment(resource))
            append('/')
            append(encodePathSegment(type))
            append('/')
            append(encodePathSegment(id))
            append(extraPart)
            append(".json")
        }
    }

    private fun encodePathSegment(raw: String): String =
        encodeComponent(raw).replace("%3A", ":")

    private fun encodeComponent(raw: String): String =
        URLEncoder.encode(raw, Charsets.UTF_8.name()).replace("+", "%20")
}
