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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.MockCatalog
import com.cliuwu.app.ui.components.Artwork
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.PosterCard
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten

@Composable
fun LibraryScreen(
    onOpenDetail: (String) -> Unit,
    onPlay: (String, Int) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf("Tiếp tục") }
    val tabs = listOf("Tiếp tục", "Yêu thích", "Lịch sử", "Tải về")
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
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
                MockCatalog.continueWatching.forEach { media ->
                    ContinueCard(
                        media = media,
                        onClick = { onOpenDetail(media.id) },
                        onPlay = { onPlay(media.id, 3) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Đã lưu",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ivory,
                        modifier = Modifier.weight(1f),
                    )
                    Text("6 mục", style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                SavedGrid(items = MockCatalog.all.take(6), onOpenDetail = onOpenDetail)
            }
            "Yêu thích" -> {
                Text(
                    "Đã lưu · ${MockCatalog.all.size} mục",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                SavedGrid(items = MockCatalog.all, onOpenDetail = onOpenDetail)
            }
            "Lịch sử" -> EmptyHint(
                text = "Chưa có lịch sử xem. Phát một bộ phim để bắt đầu.",
                modifier = Modifier.padding(top = 48.dp),
            )
            else -> EmptyHint(
                text = "Chưa có bản tải về. Tính năng tải xuống sẽ có ở giai đoạn sau.",
                modifier = Modifier.padding(top = 48.dp),
            )
        }
    }
}

@Composable
private fun ContinueCard(
    media: MediaItem,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 112.dp, height = 64.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            Artwork(media.style, Modifier.size(width = 112.dp, height = 64.dp))
            val progress = media.progress ?: 0f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(Tungsten),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.titleSmall,
                color = Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = media.progressLabel ?: media.meta,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Tungsten)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Phát tiếp",
                tint = Ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SavedGrid(
    items: List<MediaItem>,
    onOpenDetail: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { media ->
                    PosterCard(
                        media = media,
                        onClick = { onOpenDetail(media.id) },
                        modifier = Modifier.weight(1f),
                        showSubtitle = false,
                    )
                }
                repeat(3 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
