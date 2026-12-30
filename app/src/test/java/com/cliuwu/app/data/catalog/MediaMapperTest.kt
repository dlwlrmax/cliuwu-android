package com.cliuwu.app.data.catalog

import com.cliuwu.app.data.addon.AddonJson
import com.cliuwu.app.data.addon.MetaBehaviorHints
import com.cliuwu.app.data.addon.MetaDetail
import com.cliuwu.app.data.addon.MetaPreview
import com.cliuwu.app.data.addon.MetaResponse
import com.cliuwu.app.data.addon.TestFixtures
import com.cliuwu.app.data.addon.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaMapperTest {

    @Test
    fun metaPreviewMapsToPosterMediaItem() {
        val preview = MetaPreview(
            id = "tt100",
            type = "movie",
            name = "Real Movie",
            poster = "https://example.com/poster.jpg",
            background = "https://example.com/backdrop.jpg",
            releaseInfo = "2024",
            imdbRating = "7.9",
            genres = listOf("Sci-Fi", "Action"),
        )

        val media = preview.toMediaItem()

        assertEquals("tt100", media.id)
        assertEquals("Real Movie", media.title)
        assertEquals("movie", media.type)
        assertEquals(2024, media.year)
        assertEquals(7.9, media.rating, 0.001)
        assertEquals("https://example.com/poster.jpg", media.posterUrl)
        assertEquals("https://example.com/backdrop.jpg", media.backdropUrl)
        assertEquals(listOf("Sci-Fi", "Action"), media.genres)
        assertTrue(media.meta.contains("2024"))
        assertTrue(media.meta.contains("Sci-Fi"))
    }

    @Test
    fun metaDetailMapsEpisodesAndDefaultVideoId() {
        val response = AddonJson.instance.decodeFromString<MetaResponse>(TestFixtures.read("meta.json"))
        val detail = checkNotNull(response.meta)

        val media = detail.toMediaItem()
        val episodes = detail.toEpisodes()

        assertEquals("tt1234567", media.id)
        assertEquals("series", media.type)
        assertEquals(8.4, media.rating, 0.001)
        assertEquals("https://example.com/poster.jpg", media.posterUrl)
        assertEquals("https://example.com/backdrop.jpg", media.backdropUrl)
        assertEquals(2, episodes.size)
        assertEquals(
            EpisodeFields(
                number = 1,
                season = 1,
                videoId = "tt1234567:1:1",
                title = "Tín hiệu",
                duration = "48 min",
            ),
            EpisodeFields(
                number = episodes[0].number,
                season = episodes[0].season,
                videoId = episodes[0].videoId,
                title = episodes[0].title,
                duration = episodes[0].duration,
            ),
        )
        assertEquals("Bóng tối tĩnh lặng", episodes[1].title)
        assertEquals("tt1234567:1:2", episodes[1].videoId)
        assertEquals("tt1234567:1:1", detail.defaultVideoId())
        assertNotNull(media.style)
    }

    @Test
    fun movieTrailerVideosDoNotBecomeEpisodesAndDefaultVideoIdIsMovieId() {
        val detail = AddonJson.instance.decodeFromString<MetaDetail>(
            """
            {"id":"tt500","type":"movie","name":"Trailer Movie","videos":[
              {"id":"tt500:trailer","title":"Official Trailer"}
            ]}
            """.trimIndent(),
        )

        assertTrue(detail.toEpisodes().isEmpty())
        assertEquals("tt500", detail.defaultVideoId())
    }

    @Test
    fun seriesVideosWithoutEpisodeNumbersReturnNoEpisodesAndFallBackToId() {
        val detail = AddonJson.instance.decodeFromString<MetaDetail>(
            """
            {"id":"tt600","type":"series","name":"Trailer Series","videos":[
              {"id":"tt600:trailer","title":"Official Trailer","season":0}
            ]}
            """.trimIndent(),
        )

        assertTrue(detail.toEpisodes().isEmpty())
        assertEquals("tt600", detail.defaultVideoId())
    }

    @Test
    fun behaviorHintsDefaultVideoIdWinsOverMovieId() {
        val detail = MetaDetail(
            id = "tt501",
            type = "movie",
            name = "Live Movie",
            videos = listOf(Video(id = "tt501:trailer", title = "Trailer")),
            behaviorHints = MetaBehaviorHints(defaultVideoId = "tt501:custom"),
        )

        assertTrue(detail.toEpisodes().isEmpty())
        assertEquals("tt501:custom", detail.defaultVideoId())
    }

    private data class EpisodeFields(
        val number: Int,
        val season: Int?,
        val videoId: String,
        val title: String,
        val duration: String,
    )
}
