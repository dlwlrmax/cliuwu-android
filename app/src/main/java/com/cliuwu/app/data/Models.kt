package com.cliuwu.app.data

enum class ArtStyle {
    AmberNight,
    OceanDusk,
    Garden,
    NeonCity,
    RedSun,
    Moonlit,
    MintWave,
    VioletRain,
}

data class Episode(
    val number: Int,
    val title: String,
    val duration: String,
    val progress: Float? = null,
    val season: Int? = null,
    val videoId: String = "",
    val thumbnailUrl: String? = null,
)

data class MediaItem(
    val id: String,
    val title: String,
    val year: Int,
    val rating: Double,
    val meta: String,
    val synopsis: String,
    val style: ArtStyle,
    val progress: Float? = null,
    val progressLabel: String? = null,
    val episodes: List<Episode> = emptyList(),
    val genres: List<String> = emptyList(),
    val type: String = "movie",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
)

data class StreamSource(
    val provider: String,
    val title: String,
    val detail: String,
    val cached: Boolean,
)

data class AddonEntry(
    val id: String,
    val initial: String,
    val name: String,
    val description: String,
    val enabled: Boolean,
)
