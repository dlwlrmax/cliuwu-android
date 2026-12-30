package com.cliuwu.app.data.repository

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.addon.Stream
import com.cliuwu.app.data.addon.StreamBehaviorHints
import com.cliuwu.app.data.catalog.StreamOption

object StreamOptionSupport {
    fun streamOption(
        url: String? = "https://stream.test/video.mkv",
        bingeGroup: String? = null,
    ): StreamOption = StreamOption(
        addonName = "Test",
        stream = Stream(
            name = "Test stream",
            url = url,
            behaviorHints = StreamBehaviorHints(bingeGroup = bingeGroup),
        ),
        index = 0,
    )

    fun selection(
        videoId: String = "tt1:1:1",
        label: String = "S01E01",
        stream: StreamOption = streamOption(),
        nextEpisodes: List<PlaybackEpisode> = emptyList(),
    ): PlaybackSelection = PlaybackSelection(
        mediaId = "tt1",
        mediaType = "series",
        mediaTitle = "Test Show",
        episodeLabel = label,
        artStyle = ArtStyle.AmberNight,
        backdropUrl = "https://back.test/tt1.jpg",
        posterUrl = "https://poster.test/tt1.jpg",
        videoId = videoId,
        stream = stream,
        subtitles = emptyList(),
        nextEpisodes = nextEpisodes,
    )
}
