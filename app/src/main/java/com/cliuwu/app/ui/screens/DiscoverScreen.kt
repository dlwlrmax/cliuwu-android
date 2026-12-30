package com.cliuwu.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.data.catalog.toMediaItem
import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.InstalledAddon
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.ErrorState
import com.cliuwu.app.ui.components.PosterCard
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val discoverTypes = listOf(
    "movie" to "Phim",
    "series" to "Series",
)

@Composable
fun DiscoverScreen(
    catalog: CatalogRepository,
    addonRepository: AddonRepository,
    onOpenDetail: (type: String, id: String) -> Unit,
    onOpenAddons: () -> Unit,
) {
    val addonsFlow = remember(addonRepository) { addonRepository.observeAddons() }
    val addons by addonsFlow.collectAsStateWithLifecycle<List<InstalledAddon>?>(initialValue = null)
    val addonList = addons.orEmpty()
    val addonKey = addons?.joinToString("|") { "${it.baseUrl}:${it.enabled}:${it.position}" }
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("movie") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<com.cliuwu.app.data.addon.MetaPreview>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(addonKey, type) {
        genre = null
        val currentAddons = addons ?: return@LaunchedEffect
        if (currentAddons.isEmpty()) {
            genres = emptyList()
            return@LaunchedEffect
        }
        genres = try {
            catalog.genres(type)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyList()
        }
    }

    LaunchedEffect(addonKey, type, genre, query, reloadKey) {
        val currentAddons = addons ?: return@LaunchedEffect
        if (currentAddons.isEmpty()) {
            results = emptyList()
            error = null
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            if (query.isNotBlank()) {
                delay(350)
                results = catalog.search(query, type)
            } else {
                results = catalog.browse(type = type, genre = genre)
            }
            error = null
            loading = false
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            error = exception.message ?: "Không tải được danh sách"
            results = emptyList()
            loading = false
        }
    }

    val mediaItems = remember(results) { results.map { it.toMediaItem() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Khám phá",
            style = MaterialTheme.typography.headlineMedium,
            color = Ivory,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Tìm phim, show, anime…", color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Muted) },
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Tungsten,
                unfocusedBorderColor = Border,
                cursorColor = Tungsten,
                focusedTextColor = Ivory,
                unfocusedTextColor = Ivory,
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            discoverTypes.forEach { (value, label) ->
                val selected = value == type
                FilterChip(
                    selected = selected,
                    onClick = { type = value },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.focusRing(RoundedCornerShape(50)),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Surface,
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
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (genres.isNotEmpty()) {
                item(key = "all") {
                    GenreChip(
                        label = "Tất cả",
                        selected = genre == null,
                        onClick = { genre = null },
                    )
                }
                items(genres, key = { it }) { item ->
                    GenreChip(
                        label = item,
                        selected = genre == item,
                        onClick = { genre = if (genre == item) null else item },
                    )
                }
            }
        }

        if (addonList.isEmpty() && !loading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyHint("Chưa có addon nào. Thêm addon để tìm kiếm và duyệt catalog.")
                Button(
                    onClick = onOpenAddons,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Tungsten, contentColor = Ink),
                ) {
                    Text("Thêm addon", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else if (error != null) {
            ErrorState(
                message = error ?: "Không tải được danh sách",
                onRetry = { reloadKey += 1 },
                modifier = Modifier.weight(1f),
            )
        } else if (mediaItems.isEmpty() && !loading) {
            EmptyHint(
                text = if (query.isNotBlank()) {
                    "Không tìm thấy kết quả cho “${query.trim()}”."
                } else {
                    "Không có mục nào trong catalog này."
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(mediaItems, key = { "${it.type}:${it.id}" }) { media ->
                        PosterCard(
                            media = media,
                            onClick = { onOpenDetail(media.type, media.id) },
                            modifier = Modifier.fillMaxWidth(),
                            showSubtitle = false,
                        )
                    }
                }
                if (loading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                    ) {
                        CircularProgressIndicator(color = Tungsten, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        modifier = Modifier.focusRing(RoundedCornerShape(50)),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Surface,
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
