package com.cliuwu.app.data

object MockCatalog {

    private val signalEpisodes = listOf(
        Episode(1, "Tín hiệu", "48 phút"),
        Episode(2, "Bóng tối tĩnh lặng", "52 phút"),
        Episode(3, "Mặt nạ", "47 phút", progress = 0.62f),
        Episode(4, "Người gác đèn", "50 phút"),
        Episode(5, "Vực sâu", "49 phút"),
        Episode(6, "Tiếng vọng", "51 phút"),
        Episode(7, "Rạng đông giả", "46 phút"),
        Episode(8, "Đêm sâu không đáy", "58 phút"),
    )

    val continueWatching = listOf(
        MediaItem(
            id = "dem-sau",
            title = "Đêm Sâu Không Đáy",
            year = 2026,
            rating = 8.4,
            meta = "2026 · 8 tập · Sci-Fi",
            synopsis = "Một trạm nghiên cứu ngoài khơi nhận tín hiệu lạ từ đáy biển. Khi ca trực đêm mất liên lạc, kỹ sư Linh phải chọn giữa sự thật và những người còn sống.",
            style = ArtStyle.AmberNight,
            progress = 0.62f,
            progressLabel = "S2 E3 · còn 42 phút",
            episodes = signalEpisodes,
            genres = listOf("Sci-Fi", "Bí ẩn", "Chính kịch"),
        ),
        MediaItem(
            id = "tram-khong",
            title = "Trạm Không",
            year = 2025,
            rating = 7.9,
            meta = "2025 · 6 tập · Phiêu lưu",
            synopsis = "Một nhóm kỹ sư vận hành trạm thu phát cuối cùng trước khi thành phố chìm trong bóng tối.",
            style = ArtStyle.Moonlit,
            progress = 0.28f,
            progressLabel = "S1 E2 · còn 31 phút",
            episodes = listOf(
                Episode(1, "Đèn hiệu", "44 phút"),
                Episode(2, "Khoảng lặng", "46 phút", progress = 0.28f),
                Episode(3, "Bão tầng cao", "48 phút"),
            ),
            genres = listOf("Phiêu lưu", "Sci-Fi"),
        ),
        MediaItem(
            id = "vuon-ky-uc",
            title = "Vườn Ký Ức",
            year = 2026,
            rating = 8.1,
            meta = "2026 · 10 tập · Chính kịch",
            synopsis = "Một kiến trúc sư trở về ngôi nhà cũ và tìm thấy những lá thư chưa từng được gửi đi.",
            style = ArtStyle.Garden,
            progress = 0.44f,
            progressLabel = "S1 E4 · còn 26 phút",
            episodes = listOf(
                Episode(1, "Nhà kính", "45 phút"),
                Episode(4, "Hạt giống", "47 phút", progress = 0.44f),
            ),
            genres = listOf("Chính kịch"),
        ),
        MediaItem(
            id = "tin-hieu-cuoi",
            title = "Tín Hiệu Cuối",
            year = 2024,
            rating = 8.6,
            meta = "2024 · 8 tập · Giật gân",
            synopsis = "Một kỹ thuật viên vô tuyến phát hiện tín hiệu lặp lại mỗi đêm, và nó đang trả lời cô.",
            style = ArtStyle.RedSun,
            progress = 0.78f,
            progressLabel = "S1 E6 · còn 12 phút",
            episodes = listOf(
                Episode(1, "Sóng ngắn", "42 phút"),
                Episode(6, "Phản hồi", "44 phút", progress = 0.78f),
            ),
            genres = listOf("Giật gân", "Sci-Fi"),
        ),
    )

    val newMovies = listOf(
        MediaItem(
            id = "bien-lang",
            title = "Biển Lặng",
            year = 2026,
            rating = 7.8,
            meta = "2026 · 1h52 · Chính kịch",
            synopsis = "Hai người xa lạ gặp nhau trên chuyến phà cuối ngày và cùng chờ một cơn bão không đến.",
            style = ArtStyle.OceanDusk,
            genres = listOf("Chính kịch"),
        ),
        MediaItem(
            id = "den-do",
            title = "Đèn Đỏ",
            year = 2025,
            rating = 8.0,
            meta = "2025 · 1h48 · Hành động",
            synopsis = "Một tài xế qua đêm chứng kiến vụ trao đổi bí mật và bị cuốn vào cuộc truy đuổi khắp thành phố.",
            style = ArtStyle.NeonCity,
            genres = listOf("Hành động", "Giật gân"),
        ),
        MediaItem(
            id = "mua-ha-cuoi",
            title = "Mùa Hạ Cuối",
            year = 2025,
            rating = 7.6,
            meta = "2025 · 1h36 · Tình cảm",
            synopsis = "Mùa hè cuối cấp, bốn người bạn quyết định thực hiện lời hứa dang dở từ mười năm trước.",
            style = ArtStyle.MintWave,
            genres = listOf("Tình cảm", "Học đường"),
        ),
        MediaItem(
            id = "nguoi-giu-mua",
            title = "Người Giữ Mưa",
            year = 2026,
            rating = 8.2,
            meta = "2026 · 7 tập · Kỳ ảo",
            synopsis = "Ở vùng đất không bao giờ ngừng mưa, một cô gái nhận ra cơn mưa đang kể lại ký ức của người chết.",
            style = ArtStyle.VioletRain,
            genres = listOf("Kỳ ảo", "Bí ẩn"),
        ),
    )

    val all: List<MediaItem> = continueWatching + newMovies

    val genres: List<String> = listOf("Tất cả", "Sci-Fi", "Chính kịch", "Hành động", "Bí ẩn", "Phiêu lưu")

    fun byId(id: String): MediaItem? = all.firstOrNull { it.id == id }

    fun search(query: String, genre: String): List<MediaItem> {
        val needle = query.trim()
        return all.filter { item ->
            val matchesQuery = needle.isEmpty() ||
                item.title.contains(needle, ignoreCase = true) ||
                item.genres.any { it.contains(needle, ignoreCase = true) }
            val matchesGenre = genre == "Tất cả" || item.genres.contains(genre)
            matchesQuery && matchesGenre
        }
    }

    fun sources(mediaId: String): List<StreamSource> {
        val suffix = if (mediaId == "dem-sau") "S02E03" else "S01E01"
        return listOf(
            StreamSource("Torrentio · Real-Debrid", "1080p WEB-DL", "$suffix · 4.2 GB · en, vi", cached = true),
            StreamSource("Torrentio · Real-Debrid", "720p HDTV", "$suffix · 1.1 GB · en", cached = false),
            StreamSource("Torrentio · Real-Debrid", "2160p HDR", "$suffix · 9.8 GB · en", cached = true),
            StreamSource("TorBox", "1080p H.265", "$suffix · 3.4 GB · vi", cached = true),
            StreamSource("Direct", "1080p MP4", "$suffix · 2.1 GB · vi", cached = false),
        )
    }

    val addons = listOf(
        AddonEntry("cinemeta", "C", "Cinemeta", "Catalog · Metadata", true),
        AddonEntry("torrentio", "T", "Torrentio", "Stream · Real-Debrid", true),
        AddonEntry("opensubtitles", "S", "OpenSubtitles", "Phụ đề · 12 ngôn ngữ", true),
        AddonEntry("torbox", "B", "TorBox", "Stream · Chưa cấu hình", false),
        AddonEntry("watchhub", "W", "WatchHub", "Catalog · Phim lẻ", true),
    )
}
