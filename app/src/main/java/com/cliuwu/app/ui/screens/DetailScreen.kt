package com.cliuwu.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.Episode
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.catalog.StreamOption
import com.cliuwu.app.data.catalog.defaultVideoId
import com.cliuwu.app.data.catalog.toMediaItem
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.data.repository.MediaDetail
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.nextEpisodesAfter
import com.cliuwu.app.data.repository.StreamsResult
import com.cliuwu.app.data.repository.SubtitleOption
import com.cliuwu.app.ui.components.ArtBackdrop
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.ErrorState
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.components.LoadingState
import com.cliuwu.app.ui.MediaActions
import com.cliuwu.app.ui.components.Tag
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Cached
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class PickerTarget(
    val videoId: String,
    val label: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    type: String,
    mediaId: String,
    catalog: CatalogRepository,
    preferences: AppPreferences,
    library: LibraryRepository,
    requestedVideoId: String? = null,
    onBack: () -> Unit,
    onPlay: (PlaybackSelection) -> Unit,
    onOpenAddons: () -> Unit = {},
) {
    val favoriteFlow = remember(mediaId, type, library) {
        library.observeIsFavorite(mediaId, type)
    }
    val favorite by favoriteFlow.collectAsStateWithLifecycle(initialValue = false)
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

    LaunchedEffect(type, mediaId, reloadKey) {
        loading = true
        error = null
        try {
            detail = catalog.fetchMeta(type, mediaId)
            error = null
            loading = false
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            error = exception.message ?: "Không tải được thông tin phim"
            loading = false
        }
    }

    val loaded = detail
    if (loaded == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Ink),
        ) {
            RoundIconButton(
                onClick = onBack,
                contentDescription = "Quay lại",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(12.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Ivory)
            }
            when {
                loading -> LoadingState(
                    text = "Đang tải thông tin…",
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> ErrorState(
                    message = error ?: "Không tải được thông tin phim",
                    onRetry = { reloadKey += 1 },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        return
    }

    val media = remember(loaded) { loaded.meta.toMediaItem() }
    val episodes = media.episodes
    val defaultVideoId = remember(loaded, requestedVideoId) {
        requestedVideoId?.takeIf { it.isNotBlank() } ?: loaded.meta.defaultVideoId()
    }
    val defaultEpisode = episodes.firstOrNull { it.videoId == defaultVideoId } ?: episodes.firstOrNull()
    val defaultTarget = remember(media, defaultEpisode, defaultVideoId) {
        if (defaultEpisode != null) {
            PickerTarget(defaultEpisode.videoId, episodeLabel(defaultEpisode))
        } else {
            PickerTarget(
                videoId = defaultVideoId,
                label = if (media.type == "series") "Series" else "Phim lẻ",
            )
        }
    }

    DetailContent(
        media = media,
        favorite = favorite,
        defaultVideoId = defaultVideoId,
        onBack = onBack,
        onToggleFavorite = { library.toggleFavoriteAsync(media) },
        onPlayDefault = { pickerTarget = defaultTarget },
        onEpisodeClick = { episode -> pickerTarget = PickerTarget(episode.videoId, episodeLabel(episode)) },
        onOpenAddons = onOpenAddons,
    )

    val target = pickerTarget
    if (target != null) {
        StreamPickerSheet(
            media = media,
            target = target,
            catalog = catalog,
            preferences = preferences,
            onDismiss = { pickerTarget = null },
            onSelect = { option ->
                pickerTarget = null
                onPlay(
                    PlaybackSelection(
                        mediaId = media.id,
                        mediaType = media.type,
                        mediaTitle = media.title,
                        episodeLabel = target.label,
                        artStyle = media.style,
                        backdropUrl = media.backdropUrl,
                        posterUrl = media.posterUrl,
                        videoId = target.videoId,
                        stream = option,
                        subtitles = option.stream.subtitles.map { subtitle ->
                            SubtitleOption(option.addonName, subtitle)
                        },
                        nextEpisodes = nextEpisodesAfter(media.episodes, target.videoId),
                    ),
                )
            },
        )
    }
}

private fun episodeLabel(episode: Episode): String {
    val season = episode.season
    return if (season != null) "S${season} E${episode.number}" else "E${episode.number}"
}

@Composable
private fun DetailContent(
    media: MediaItem,
    favorite: Boolean,
    defaultVideoId: String,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayDefault: () -> Unit,
    onEpisodeClick: (Episode) -> Unit,
    onOpenAddons: () -> Unit,
) {
    val episodes = media.episodes
    val seasonGroups = remember(episodes) { episodes.groupBy { it.season } }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            DetailHeader(
                media = media,
                favorite = favorite,
                onBack = onBack,
                onToggleFavorite = onToggleFavorite,
                onPlay = onPlayDefault,
                onOpenAddons = onOpenAddons,
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = media.meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.weight(1f),
                    )
                    if (media.rating > 0.0) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Tungsten,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f", media.rating),
                            style = MaterialTheme.typography.bodySmall,
                            color = Tungsten,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (media.synopsis.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = media.synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ivory.copy(alpha = 0.84f),
                    )
                }
                if (episodes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onPlayDefault,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Tungsten),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tungsten),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chọn nguồn phát", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Border),
                )
            }
        }
        seasonGroups.forEach { (season, seasonEpisodes) ->
            item(key = "season-header:${season ?: "none"}") {
                SeasonHeader(season = season, count = seasonEpisodes.size)
            }
            items(
                items = seasonEpisodes,
                key = { episode -> "${season ?: ""}:${episode.videoId.ifBlank { episode.number.toString() }}" },
            ) { episode ->
                EpisodeRow(
                    episode = episode,
                    style = media.style,
                    selected = episode.videoId == defaultVideoId,
                    onClick = { onEpisodeClick(episode) },
                )
            }
        }
        if (episodes.size > 1) {
            item {
                TextButton(
                    onClick = onPlayDefault,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "Xem tất cả ${episodes.size} tập",
                        style = MaterialTheme.typography.labelMedium,
                        color = Tungsten,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(
    media: MediaItem,
    favorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    onOpenAddons: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp),
    ) {
        ArtBackdrop(media.style, Modifier.matchParentSize(), imageUrl = media.backdropUrl)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.48f to Ink.copy(alpha = 0.25f),
                        0.76f to Ink.copy(alpha = 0.86f),
                        1f to Ink,
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(onClick = onBack, contentDescription = "Quay lại") {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Ivory)
            }
            Spacer(Modifier.weight(1f))
            RoundIconButton(onClick = onToggleFavorite, contentDescription = "Yêu thích") {
                Icon(
                    imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (favorite) Tungsten else Ivory,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(onClick = { menuExpanded = true }, contentDescription = "Tùy chọn") {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = Ivory)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Surface,
                ) {
                    DropdownMenuItem(
                        text = { Text("Chia sẻ", color = Ivory) },
                        onClick = {
                            menuExpanded = false
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    MediaActions.shareText(media.title, media.meta, media.id),
                                )
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Chia sẻ")) }
                                .onFailure {
                                    Toast.makeText(context, "Không thể chia sẻ", Toast.LENGTH_SHORT).show()
                                }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Sao chép ID", color = Ivory) },
                        onClick = {
                            menuExpanded = false
                            clipboard.setText(AnnotatedString(media.id))
                            Toast.makeText(context, "Đã sao chép ID", Toast.LENGTH_SHORT).show()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Quản lý addon", color = Ivory) },
                        onClick = {
                            menuExpanded = false
                            onOpenAddons()
                        },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Ivory,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Tungsten,
                        contentColor = Ink,
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Phát", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (favorite) Tungsten else Ivory,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (favorite) "Đã lưu" else "Lưu", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Ink.copy(alpha = 0.5f))
            .focusRing(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SeasonHeader(season: Int?, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (season != null) "Mùa $season" else "Danh sách tập",
            style = MaterialTheme.typography.titleSmall,
            color = Ivory,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "$count tập",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    style: ArtStyle,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Elevated else Color.Transparent)
            .border(
                1.dp,
                if (selected) Tungsten else Color.Transparent,
                RoundedCornerShape(14.dp),
            )
            .focusRing(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 122.dp, height = 72.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            ArtBackdrop(style, Modifier.matchParentSize(), imageUrl = episode.thumbnailUrl)
            if (episode.progress != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(episode.progress)
                            .height(3.dp)
                            .background(Tungsten),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (episode.season != null) "S${episode.season} E${episode.number}" else "E${episode.number}",
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
            )
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall,
                color = Ivory,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.duration.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = episode.duration,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Phát ${episode.title}",
            tint = if (selected) Tungsten else Muted,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamPickerSheet(
    media: MediaItem,
    target: PickerTarget,
    catalog: CatalogRepository,
    preferences: AppPreferences,
    onDismiss: () -> Unit,
    onSelect: (StreamOption) -> Unit,
) {
    var result by remember { mutableStateOf<StreamsResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("Tất cả") }
    val autoNext by preferences.autoPlayNext.collectAsStateWithLifecycle(initialValue = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(target.videoId, reloadKey) {
        loading = true
        error = null
        try {
            result = catalog.fetchStreams(media.type, target.videoId)
            error = null
            loading = false
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            error = exception.message ?: "Không tải được nguồn phát"
            loading = false
        }
    }

    val streams = result?.streams.orEmpty()
    val filters = remember(streams) { buildFilters(streams) }
    LaunchedEffect(filters) {
        if (filter !in filters) filter = "Tất cả"
    }
    val filtered = remember(streams, filter) { filterStreams(streams, filter) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Chọn nguồn", style = MaterialTheme.typography.titleLarge, color = Ivory)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${target.label} · ${media.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Muted)
                }
            }

            when {
                loading -> LoadingState(text = "Đang tìm nguồn phát…")
                error != null -> ErrorState(
                    message = error ?: "Không tải được nguồn phát",
                    onRetry = { reloadKey += 1 },
                )
                result != null -> {
                    if (filters.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filters, key = { it }) { item ->
                                val selected = item == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { filter = item },
                                    label = { Text(item, style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.focusRing(RoundedCornerShape(50)),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Elevated,
                                        labelColor = Muted,
                                        selectedContainerColor = Tungsten,
                                        selectedLabelColor = Ink,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = Border,
                                        selectedBorderColor = Tungsten,
                                    ),
                                )
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyHint(
                            if (streams.isEmpty()) {
                                "Không tìm thấy nguồn phát. Kiểm tra addon stream hoặc cấu hình TorBox."
                            } else {
                                "Không có nguồn phù hợp bộ lọc “$filter”."
                            },
                        )
                    } else {
                        filtered.groupBy { it.addonName }.forEach { (provider, group) ->
                            Row(
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Elevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = provider.firstOrNull()?.uppercase() ?: "A",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Ivory,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = provider,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Ivory,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${group.size} nguồn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                            group.forEach { option ->
                                SourceRow(option = option, onClick = { onSelect(option) })
                            }
                        }
                    }
                    val sourceErrors = result?.errors.orEmpty()
                    if (sourceErrors.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Một số addon báo lỗi:",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                        )
                        sourceErrors.take(3).forEach { message ->
                            Text(
                                text = "· $message",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Border),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Tự động phát tập tiếp theo",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ivory,
                    )
                    Text(
                        "Chuyển sang tập tiếp theo khi hết phim",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                Switch(
                    checked = autoNext,
                    onCheckedChange = { enabled ->
                        scope.launch { preferences.setAutoPlayNext(enabled) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFFFFF9EE),
                        checkedTrackColor = Tungsten,
                        checkedBorderColor = Tungsten,
                        uncheckedThumbColor = Muted,
                        uncheckedTrackColor = Elevated,
                        uncheckedBorderColor = Border,
                    ),
                )
            }
        }
    }
}

private fun buildFilters(streams: List<StreamOption>): List<String> = buildList {
    add("Tất cả")
    if (streams.any { it.isCached }) add("Cached")
    listOf("1080p", "HEVC", "Vietsub", "4K").forEach { token ->
        if (streams.any { it.searchText.contains(token, ignoreCase = true) }) add(token)
    }
}

private fun filterStreams(streams: List<StreamOption>, filter: String): List<StreamOption> =
    when (filter) {
        "Tất cả" -> streams
        "Cached" -> streams.filter { it.isCached }
        else -> streams.filter { it.searchText.contains(filter, ignoreCase = true) }
    }

@Composable
private fun SourceRow(option: StreamOption, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .alpha(if (option.isPlayable) 1f else 0.62f)
            .clip(RoundedCornerShape(14.dp))
            .background(Elevated)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .focusRing(RoundedCornerShape(14.dp))
            .clickable(enabled = option.isPlayable, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = option.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (option.isCached) {
                    Spacer(Modifier.width(8.dp))
                    Tag(text = "Cached", color = Cached)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = option.displayDetail,
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                fontSize = 10.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (option.isPlayable) Tungsten else Elevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = if (option.isPlayable) "Phát" else "Cần debrid",
                tint = if (option.isPlayable) Ink else Muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
