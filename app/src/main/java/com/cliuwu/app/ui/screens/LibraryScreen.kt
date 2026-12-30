package com.cliuwu.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.repository.HistoryItem
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.components.PosterCard
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten

@Composable
fun LibraryScreen(
    library: LibraryRepository,
    onOpenDetail: (type: String, id: String) -> Unit,
    onOpenVideo: (type: String, id: String, videoId: String) -> Unit = { type, id, _ ->
        onOpenDetail(type, id)
    },
) {
    var tab by rememberSaveable { mutableStateOf("Tiếp tục") }
    val tabs = listOf("Tiếp tục", "Yêu thích", "Lịch sử", "Tải về")
    val continueWatching by remember(library) { library.observeContinueWatching() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val favorites by remember(library) { library.observeFavorites() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val history by remember(library) { library.observeHistory() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Thư viện",
            style = MaterialTheme.typography.headlineMedium,
            color = Ivory,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
        )
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Surface)
                .border(1.dp, Border, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            tabs.forEach { label ->
                val selected = label == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Tungsten else Color.Transparent)
                        .focusRing(RoundedCornerShape(50))
                        .clickable { tab = label }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Ink else Muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        when (tab) {
            "Tiếp tục" -> {
                if (continueWatching.isEmpty()) {
                    EmptyHint(
                        text = "Chưa có phim đang xem. Bắt đầu phát một bộ phim để tiếp tục sau.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                } else {
                    LibraryPosterGrid(
                        items = continueWatching.map { item ->
                            LibraryCard(
                                key = item.videoId,
                                type = item.mediaType,
                                id = item.mediaId,
                                videoId = item.videoId,
                                media = item.toMediaItem(),
                            )
                        },
                        onOpenDetail = onOpenDetail,
                        onOpenVideo = onOpenVideo,
                    )
                }
            }
            "Yêu thích" -> {
                if (favorites.isEmpty()) {
                    EmptyHint(
                        text = "Chưa có mục yêu thích nào. Nhấn trái tim ở trang phim để lưu.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                } else {
                    LibraryPosterGrid(
                        items = favorites.map { item ->
                            LibraryCard(
                                key = "${item.mediaType}:${item.mediaId}",
                                type = item.mediaType,
                                id = item.mediaId,
                                videoId = null,
                                media = item.toMediaItem(),
                            )
                        },
                        onOpenDetail = onOpenDetail,
                        onOpenVideo = onOpenVideo,
                    )
                }
            }
            "Lịch sử" -> {
                if (history.isEmpty()) {
                    EmptyHint(
                        text = "Chưa có lịch sử xem.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                } else {
                    HistoryList(items = history, onOpenDetail = onOpenDetail)
                }
            }
            else -> {
                EmptyHint(
                    text = "Chưa có bản tải về.",
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
        }
    }
}

private data class LibraryCard(
    val key: String,
    val type: String,
    val id: String,
    val videoId: String?,
    val media: MediaItem,
)

@Composable
private fun LibraryPosterGrid(
    items: List<LibraryCard>,
    onOpenDetail: (type: String, id: String) -> Unit,
    onOpenVideo: (type: String, id: String, videoId: String) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.key }) { card ->
            PosterCard(
                media = card.media,
                onClick = {
                    val videoId = card.videoId
                    if (videoId != null) {
                        onOpenVideo(card.type, card.id, videoId)
                    } else {
                        onOpenDetail(card.type, card.id)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HistoryList(
    items: List<HistoryItem>,
    onOpenDetail: (type: String, id: String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.videoId }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .focusRing(RoundedCornerShape(16.dp))
                    .clickable { onOpenDetail(item.mediaType, item.mediaId) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${item.episodeLabel} · ${if (item.completed) "Đã xem" else "Đang xem"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
