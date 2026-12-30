package com.cliuwu.app.data.addon

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultAddonsTest {

    @Test
    fun parsesArrayAndNormalizesDeduplicatesPreservingOrder() {
        val json = """
            [
              "https://v3-cinemeta.strem.io/manifest.json",
              "https://v3-cinemeta.strem.io",
              " https://anime-kitsu.strem.fun/manifest.json ",
              "",
              "not a url",
              "http://remote.example/manifest.json"
            ]
        """.trimIndent()

        assertEquals(
            listOf(
                "https://v3-cinemeta.strem.io",
                "https://anime-kitsu.strem.fun",
            ),
            DefaultAddons.parse(json),
        )
    }

    @Test
    fun parsesStremioConfigItemsObject() {
        val json = """
            {
              "items": [
                "https://v3-cinemeta.strem.io/manifest.json",
                "https://opensubtitles-v3.strem.io/manifest.json"
              ]
            }
        """.trimIndent()

        assertEquals(
            listOf(
                "https://v3-cinemeta.strem.io",
                "https://opensubtitles-v3.strem.io",
            ),
            DefaultAddons.parse(json),
        )
    }

    @Test
    fun parsesStremioConfigObjectItemsAndSkipsDisabled() {
        val json = """
            {
              "items": [
                {"url": "https://v3-cinemeta.strem.io/manifest.json", "disabled": false},
                {"url": "https://anime-kitsu.strem.fun/manifest.json", "disabled": true},
                {"url": "https://opensubtitles-v3.strem.io/manifest.json"}
              ]
            }
        """.trimIndent()

        assertEquals(
            listOf(
                "https://v3-cinemeta.strem.io",
                "https://opensubtitles-v3.strem.io",
            ),
            DefaultAddons.parse(json),
        )
    }

    @Test
    fun malformedJsonReturnsEmptyList() {
        assertEquals(emptyList<String>(), DefaultAddons.parse("{not json"))
        assertEquals(emptyList<String>(), DefaultAddons.parse(""))
    }

    @Test
    fun parseResultReportsInvalidEntriesAndConfigErrors() {
        val result = DefaultAddons.parseResult(
            """
                {
                  "items": [
                    "https://v3-cinemeta.strem.io/manifest.json",
                    "",
                    "not a url",
                    {"disabled": true},
                    {"url": "http://remote.example/manifest.json"}
                  ]
                }
            """.trimIndent(),
        )

        assertEquals(listOf("https://v3-cinemeta.strem.io"), result.urls)
        assertEquals(3, result.invalidEntries)
        assertEquals(null, result.error)
        assertEquals(0, DefaultAddons.parseResult("[]").invalidEntries)
        assertEquals(
            "Missing items array",
            DefaultAddons.parseResult("{}").error?.message,
        )
        assertEquals(
            true,
            DefaultAddons.parseResult("{not json").error != null,
        )
    }
}
