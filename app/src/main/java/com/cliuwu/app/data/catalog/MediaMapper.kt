package com.cliuwu.app.data.catalog

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.Episode
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.addon.MetaDetail
import com.cliuwu.app.data.addon.MetaPreview
import com.cliuwu.app.data.addon.Video

fun MetaPreview.toMediaItem(): MediaItem = buildMediaItem(
    id = id,
    type = type,
    title = name,
    year = releaseInfo?.take(4)?.trim()?.toIntOrNull() ?: 0,
    rating = imdbRating?.toDoubleOrNull() ?: 0.0,
    meta = metaLine(releaseInfo = releaseInfo, genres = genres, extra = emptyList()),
    synopsis = description.orEmpty(),
    posterUrl = poster,
    backdropUrl = background,
    genres = genres,
    episodes = emptyList(),
)

fun MetaDetail.toMediaItem(): MediaItem {
    val episodes = toEpisodes()
    return buildMediaItem(
        id = id,
        type = type,
        title = name,
        year = releaseInfo?.take(4)?.trim()?.toIntOrNull() ?: 0,
        rating = imdbRating?.toDoubleOrNull() ?: 0.0,
        meta = metaLine(
            releaseInfo = releaseInfo,
            genres = genres,
            extra = listOfNotNull(
                runtime?.takeIf { it.isNotBlank() },
                episodes.size.takeIf { it > 0 }?.let { "$it tập" },
            ),
        ),
        synopsis = description.orEmpty(),
        posterUrl = poster,
        backdropUrl = background,
        genres = genres,
        episodes = episodes,
    )
}

fun MetaDetail.toEpisodes(): List<Episode> {
    val episodeVideos = videos.filter { it.episode != null }
    val source = when {
        episodeVideos.isNotEmpty() -> episodeVideos
        type == "movie" || type == "series" -> emptyList()
        else -> videos
    }
    return source
        .sortedWith(compareBy<Video>({ it.season ?: 0 }, { it.episode ?: 0 }))
        .mapIndexed { index, video ->
            val number = video.episode ?: (index + 1)
            Episode(
                number = number,
                title = video.title.ifBlank { "Tập $number" },
                duration = video.runtime.orEmpty(),
                season = video.season,
                videoId = video.id,
                thumbnailUrl = video.thumbnail,
            )
        }
}

fun MetaDetail.defaultVideoId(): String {
    behaviorHints.defaultVideoId?.takeIf { it.isNotBlank() }?.let { return it }
    if (type == "movie") return id
    return toEpisodes().firstOrNull()?.videoId?.takeIf { it.isNotBlank() } ?: id
}

private fun buildMediaItem(
    id: String,
    type: String,
    title: String,
    year: Int,
    rating: Double,
    meta: String,
    synopsis: String,
    posterUrl: String?,
    backdropUrl: String?,
    genres: List<String>,
    episodes: List<Episode>,
): MediaItem = MediaItem(
    id = id,
    title = title,
    year = year,
    rating = rating,
    meta = meta,
    synopsis = synopsis,
    style = styleFor(id),
    episodes = episodes,
    genres = genres,
    type = type,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
)

private fun styleFor(id: String): ArtStyle {
    val styles = ArtStyle.entries
    val index = (id.hashCode() % styles.size + styles.size) % styles.size
    return styles[index]
}

private fun metaLine(releaseInfo: String?, genres: List<String>, extra: List<String>): String {
    val parts = buildList {
        releaseInfo?.takeIf { it.isNotBlank() }?.let(::add)
        genres.take(2).filter { it.isNotBlank() }.forEach(::add)
        extra.filter { it.isNotBlank() }.forEach(::add)
    }
    return parts.distinct().joinToString(" · ")
}
