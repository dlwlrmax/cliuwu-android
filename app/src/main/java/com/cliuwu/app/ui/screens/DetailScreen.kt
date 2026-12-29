package com.cliuwu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.Episode
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.MockCatalog
import com.cliuwu.app.data.StreamSource
import com.cliuwu.app.ui.components.ArtBackdrop
import com.cliuwu.app.ui.components.Tag
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Cached
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    mediaId: String,
    onBack: () -> Unit,
    onPlay: (String, Int) -> Unit,
) {
    val media = MockCatalog.byId(mediaId) ?: MockCatalog.all.first()
    var favorite by rememberSaveable { mutableStateOf(false) }
    var selectedEpisode by remember { mutableStateOf<Episode?>(null) }
    var showSources by remember { mutableStateOf(false) }
    val currentEpisode = media.episodes.firstOrNull { it.progress != null }
        ?: media.episodes.firstOrNull()
    val playEpisode = currentEpisode?.number ?: 1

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
                onToggleFavorite = { favorite = !favorite },
                onPlay = { onPlay(media.id, playEpisode) },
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
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Tungsten,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = media.rating.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Tungsten,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = media.synopsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ivory.copy(alpha = 0.84f),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mùa 1",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ivory,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = Muted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${media.episodes.size} tập",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Border),
                )
            }
        }
        items(media.episodes, key = { it.number }) { episode ->
            EpisodeRow(
                episode = episode,
                style = media.style,
                selected = episode.progress != null,
                onClick = {
                    selectedEpisode = episode
                    showSources = true
                },
            )
        }
        item {
            TextButton(
                onClick = {
                    selectedEpisode = currentEpisode ?: media.episodes.firstOrNull()
                    showSources = true
                },
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "Xem tất cả ${media.episodes.size} tập",
                    style = MaterialTheme.typography.labelMedium,
                    color = Tungsten,
                )
            }
        }
    }

    if (showSources && selectedEpisode != null) {
        val episode = selectedEpisode ?: return
        StreamPickerSheet(
            mediaId = media.id,
            episode = episode,
            onDismiss = { showSources = false },
            onSelect = {
                showSources = false
                onPlay(media.id, episode.number)
            },
        )
    }
}

@Composable
private fun DetailHeader(
    media: MediaItem,
    favorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp),
    ) {
        ArtBackdrop(media.style, Modifier.matchParentSize())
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
                Icon(Icons.Rounded.ArrowBack, contentDescription = null, tint = Ivory)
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
            RoundIconButton(onClick = {}, contentDescription = "Thêm") {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = Ivory)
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
                RoundIconButton(onClick = {}, contentDescription = "Tải về") {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = Ivory)
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Ink.copy(alpha = 0.5f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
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
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 122.dp, height = 72.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            ArtBackdrop(style, Modifier.matchParentSize())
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
                text = "E${episode.number}",
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
            )
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall,
                color = Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = episode.duration,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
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
    mediaId: String,
    episode: Episode,
    onDismiss: () -> Unit,
    onSelect: (StreamSource) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("Tất cả") }
    var autoNext by rememberSaveable { mutableStateOf(true) }
    val allSources = remember(mediaId) { MockCatalog.sources(mediaId) }
    val sources = when (filter) {
        "Cached" -> allSources.filter { it.cached }
        "1080p" -> allSources.filter { it.title.contains("1080p") }
        else -> allSources
    }
    val filters = listOf("Tất cả", "Cached", "1080p", "Vietsub", "HEVC")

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
                        "S2 E${episode.number} · ${episode.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Muted)
                }
            }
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
            sources.groupBy { it.provider }.forEach { (provider, group) ->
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
                            text = provider.first().uppercase(),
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
                group.forEach { source ->
                    SourceRow(source = source, onClick = { onSelect(source) })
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
                    onCheckedChange = { autoNext = it },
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

@Composable
private fun SourceRow(source: StreamSource, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Elevated)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = source.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (source.cached) {
                    Spacer(Modifier.width(8.dp))
                    Tag(text = "Cached", color = Cached)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = source.detail,
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                fontSize = 10.5.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Tungsten),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
