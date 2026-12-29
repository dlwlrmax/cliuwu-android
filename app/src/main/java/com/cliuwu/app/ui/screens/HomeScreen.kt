package com.cliuwu.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.MockCatalog
import com.cliuwu.app.ui.components.ArtBackdrop
import com.cliuwu.app.ui.components.BrandHeader
import com.cliuwu.app.ui.components.PosterCard
import com.cliuwu.app.ui.components.SectionHeader
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    onOpenDetail: (String) -> Unit,
    onPlay: (String, Int) -> Unit,
    onProfileClick: () -> Unit = {},
) {
    val featured = MockCatalog.continueWatching.first()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item { BrandHeader(onProfileClick = onProfileClick) }
        item {
            FeaturedBanner(
                media = featured,
                onOpen = { onOpenDetail(featured.id) },
                onContinue = { onPlay(featured.id, 3) },
            )
        }
        item { SectionHeader("Tiếp tục xem") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(MockCatalog.continueWatching, key = { it.id }) { media ->
                    PosterCard(
                        media = media,
                        onClick = { onOpenDetail(media.id) },
                        modifier = Modifier.width(116.dp),
                    )
                }
            }
        }
        item { SectionHeader("Phim mới") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(MockCatalog.newMovies, key = { it.id }) { media ->
                    PosterCard(
                        media = media,
                        onClick = { onOpenDetail(media.id) },
                        modifier = Modifier.width(116.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedBanner(
    media: MediaItem,
    onOpen: () -> Unit,
    onContinue: () -> Unit,
) {
    val progress = media.progress ?: 0f
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .height(268.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen),
    ) {
        ArtBackdrop(media.style, Modifier.matchParentSize())
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.52f to Ink.copy(alpha = 0.35f),
                        1f to Ink.copy(alpha = 0.96f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
        ) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Ivory,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = media.progressLabel ?: media.meta,
                style = MaterialTheme.typography.bodySmall,
                color = Ivory.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(Tungsten),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${(progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = Ivory.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Tungsten,
                        contentColor = Ink,
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Tiếp tục", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("Chi tiết", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
