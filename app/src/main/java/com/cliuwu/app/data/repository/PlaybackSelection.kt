package com.cliuwu.app.data.repository

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.Episode
import com.cliuwu.app.data.catalog.StreamOption

data class PlaybackEpisode(
    val videoId: String,
    val label: String,
)

data class PlaybackSelection(
    val mediaId: String,
    val mediaType: String,
    val mediaTitle: String,
    val episodeLabel: String,
    val artStyle: ArtStyle,
    val backdropUrl: String?,
    val videoId: String,
    val stream: StreamOption,
    val subtitles: List<SubtitleOption>,
    val posterUrl: String? = null,
    val nextEpisodes: List<PlaybackEpisode> = emptyList(),
)

fun nextEpisodesAfter(episodes: List<Episode>, currentVideoId: String): List<PlaybackEpisode> {
    val index = episodes.indexOfFirst { it.videoId == currentVideoId }
    if (index < 0) return emptyList()
    return episodes.drop(index + 1).map { episode ->
        PlaybackEpisode(
            videoId = episode.videoId,
            label = episodeLabel(episode),
        )
    }
}

private fun episodeLabel(episode: Episode): String {
    val season = episode.season
    return if (season != null) "S${season} E${episode.number}" else "E${episode.number}"
}
