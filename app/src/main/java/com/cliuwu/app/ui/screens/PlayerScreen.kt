package com.cliuwu.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cliuwu.app.data.MockCatalog
import com.cliuwu.app.data.formatTime
import com.cliuwu.app.ui.components.ArtBackdrop
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten

@Composable
fun PlayerScreen(
    mediaId: String,
    episodeNumber: Int,
    onBack: () -> Unit,
) {
    val media = MockCatalog.byId(mediaId) ?: MockCatalog.all.first()
    val episode = media.episodes.firstOrNull { it.number == episodeNumber }
    var playing by rememberSaveable { mutableStateOf(true) }
    var progress by rememberSaveable { mutableStateOf(0.29f) }
    val totalSeconds = 42 * 60 + 22
    val elapsed = (totalSeconds * progress).toInt()
    val remaining = (totalSeconds - elapsed).coerceAtLeast(0)

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        ArtBackdrop(media.style, Modifier.matchParentSize())
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Ink.copy(alpha = 0.58f),
                        0.45f to Color.Transparent,
                        1f to Ink.copy(alpha = 0.92f),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "S2 E${episode?.number ?: episodeNumber} · ${episode?.title ?: media.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = {}) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = Ivory)
            }
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlCircle(size = 48.dp) {
                IconButton(
                    onClick = { progress = (progress - 0.02f).coerceAtLeast(0f) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Lùi 10 giây", tint = Ivory)
                }
            }
            Surface(
                shape = CircleShape,
                color = Ink.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, Ivory.copy(alpha = 0.25f)),
            ) {
                IconButton(
                    onClick = { playing = !playing },
                    modifier = Modifier.size(64.dp),
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Tạm dừng" else "Phát",
                        tint = Ivory,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            ControlCircle(size = 48.dp) {
                IconButton(
                    onClick = { progress = (progress + 0.02f).coerceAtMost(1f) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Tiến 10 giây", tint = Ivory)
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Slider(
                value = progress,
                onValueChange = { progress = it },
                colors = SliderDefaults.colors(
                    thumbColor = Ivory,
                    activeTrackColor = Tungsten,
                    inactiveTrackColor = Ivory.copy(alpha = 0.22f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatTime(elapsed),
                    style = MaterialTheme.typography.labelSmall,
                    color = Ivory,
                    modifier = Modifier.width(50.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "-${formatTime(remaining)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { playing = !playing }) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Tạm dừng" else "Phát",
                        tint = Ivory,
                    )
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Tập tiếp theo", tint = Ivory)
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Âm lượng", tint = Ivory)
                }
                Spacer(Modifier.weight(1f))
                TextButtonLabel("CC")
                Spacer(Modifier.width(14.dp))
                TextButtonLabel("1.0×")
                IconButton(onClick = {}) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt player", tint = Ivory)
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Toàn màn hình", tint = Ivory)
                }
            }
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Ink.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Demo controls · libmpv sẽ được tích hợp ở bước sau",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                )
            }
        }
    }
}

@Composable
private fun ControlCircle(size: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Ink.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, Ivory.copy(alpha = 0.18f)),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun TextButtonLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Ivory,
    )
}
