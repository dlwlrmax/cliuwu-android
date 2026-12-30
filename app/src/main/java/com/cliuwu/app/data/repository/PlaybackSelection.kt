package com.cliuwu.app.data.repository

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.catalog.StreamOption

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
)
