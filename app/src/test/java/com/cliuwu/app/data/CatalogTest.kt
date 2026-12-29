package com.cliuwu.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {

    @Test
    fun formatTime_formatsMinutesAndSeconds() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:07", formatTime(7))
        assertEquals("12:34", formatTime(754))
        assertEquals("0:00", formatTime(-3))
    }

    @Test
    fun byId_findsFeaturedSeries() {
        val media = MockCatalog.byId("dem-sau")
        assertEquals("Đêm Sâu Không Đáy", media?.title)
        assertEquals(8, media?.episodes?.size)
    }

    @Test
    fun search_filtersByQueryAndGenre() {
        val byQuery = MockCatalog.search("vườn", "Tất cả")
        assertEquals(listOf("vuon-ky-uc"), byQuery.map { it.id })

        val byGenre = MockCatalog.search("", "Sci-Fi")
        assertTrue(byGenre.isNotEmpty())
        assertTrue(byGenre.all { it.genres.contains("Sci-Fi") })
    }

    @Test
    fun sources_includeCachedAndUncachedOptions() {
        val sources = MockCatalog.sources("dem-sau")
        assertTrue(sources.any { it.cached })
        assertTrue(sources.any { !it.cached })
    }
}
