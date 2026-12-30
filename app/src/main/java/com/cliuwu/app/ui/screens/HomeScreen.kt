package com.cliuwu.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.catalog.toMediaItem
import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.InstalledAddon
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.CatalogRow
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.ui.components.ArtBackdrop
import com.cliuwu.app.ui.components.BrandHeader
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.ErrorState
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.components.LoadingState
import com.cliuwu.app.ui.components.PosterCard
import com.cliuwu.app.ui.components.SectionHeader
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten
import kotlinx.coroutines.CancellationException

@Composable
fun HomeScreen(
    catalog: CatalogRepository,
    addonRepository: AddonRepository,
    library: LibraryRepository,
    onOpenDetail: (type: String, id: String) -> Unit,
    onOpenVideo: (type: String, id: String, videoId: String) -> Unit = { type, id, _ ->
        onOpenDetail(type, id)
    },
    onOpenAddons: () -> Unit,
    onProfileClick: () -> Unit = {},
) {
    val continueWatching by remember(library) { library.observeContinueWatching() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val addonsFlow = remember(addonRepository) { addonRepository.observeAddons() }
    val addons by addonsFlow.collectAsStateWithLifecycle<List<InstalledAddon>?>(initialValue = null)
    val addonList = addons.orEmpty()
    val addonKey = addons?.joinToString("|") { "${it.baseUrl}:${it.enabled}:${it.position}:${it.manifest.version}" }
    var rows by remember { mutableStateOf<List<CatalogRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(addonKey, reloadKey) {
        val currentAddons = addons ?: return@LaunchedEffect
        if (currentAddons.isEmpty()) {
            rows = emptyList()
            error = null
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            rows = catalog.homeRows(maxRows = 6, perRow = 14)
            error = null
            loading = false
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            error = exception.message ?: "Không tải được catalog"
            loading = false
        }
    }

    val featured = remember(rows) { rows.firstOrNull()?.items?.firstOrNull()?.toMediaItem() }
    val addonRows = remember(rows) {
        rows.map { row ->
            row to row.items.map { it.toMediaItem() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item { BrandHeader(onProfileClick = onProfileClick) }

        if (continueWatching.isNotEmpty()) {
            item(key = "continue-header") {
                SectionHeader(
                    title = "Tiếp tục xem",
                    actionLabel = null,
                )
            }
            item(key = "continue-row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(continueWatching, key = { it.videoId }) { item ->
                        PosterCard(
                            media = item.toMediaItem(),
                            onClick = { onOpenVideo(item.mediaType, item.mediaId, item.videoId) },
                            modifier = Modifier.width(116.dp),
                        )
                    }
                }
            }
        }

        if (addonList.isEmpty() && !loading) {
            item {
                NoAddonsHero(onOpenAddons)
            }
        } else if (loading) {
            item { LoadingState(text = "Đang tải catalog…") }
        } else if (error != null) {
            item {
                ErrorState(
                    message = error ?: "Không tải được catalog",
                    onRetry = { reloadKey += 1 },
                )
            }
        } else if (featured == null) {
            item {
                EmptyHint("Các addon đã bật chưa trả về catalog nào. Kiểm tra lại addon hoặc thử lại.")
            }
        } else {
            item {
                FeaturedBanner(
                    media = featured,
                    onOpen = { onOpenDetail(featured.type, featured.id) },
                )
            }
            if (addonRows.isNotEmpty()) {
                addonRows.forEach { (row, items) ->
                    item(key = "header:${row.source.addon.baseUrl}:${row.source.catalog.type}:${row.source.catalog.id}") {
                        SectionHeader(
                            title = rowTitle(row),
                            actionLabel = null,
                        )
                    }
                    item(key = "row:${row.source.addon.baseUrl}:${row.source.catalog.type}:${row.source.catalog.id}") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items, key = { "${it.type}:${it.id}" }) { media ->
                                PosterCard(
                                    media = media,
                                    onClick = { onOpenDetail(media.type, media.id) },
                                    modifier = Modifier.width(116.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun rowTitle(row: CatalogRow): String {
    val typeLabel = when (row.source.catalog.type) {
        "series" -> "Series"
        "movie" -> "Phim"
        else -> row.source.catalog.type.replaceFirstChar { it.uppercase() }
    }
    return "${row.source.catalog.displayName()} · $typeLabel"
}

@Composable
private fun NoAddonsHero(onOpenAddons: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Bắt đầu với một addon",
            style = MaterialTheme.typography.titleLarge,
            color = Ivory,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Thêm Cinemeta để có catalog phim và series, sau đó thêm nguồn stream như Torrentio đã cấu hình TorBox.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onOpenAddons,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Tungsten, contentColor = Ink),
        ) {
            Text("Thêm addon", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FeaturedBanner(
    media: MediaItem,
    onOpen: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .height(268.dp)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        ArtBackdrop(media.style, Modifier.matchParentSize(), imageUrl = media.backdropUrl)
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
                text = listOf(media.meta, media.synopsis)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .take(110),
                style = MaterialTheme.typography.bodySmall,
                color = Ivory.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onOpen,
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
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
                Text("Xem chi tiết", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}
