package com.cliuwu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.data.repository.AddonRepository
import com.cliuwu.app.data.repository.InstalledAddon
import com.cliuwu.app.data.update.AppUpdater
import com.cliuwu.app.ui.components.AppUpdateCard
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val addonTileColors = listOf(
    Color(0xFF49341C),
    Color(0xFF452F1E),
    Color(0xFF1E3A56),
    Color(0xFF303B48),
    Color(0xFF3B2848),
)
private val addonLetterColors = listOf(
    Color(0xFFF2BE6E),
    Color(0xFFF2BE6E),
    Color(0xFF8EC2FF),
    Color(0xFFC8D1DC),
    Color(0xFFDDB6FA),
)
private val ErrorRed = Color(0xFFFF8A80)

private const val CINEMETA_MANIFEST = "https://v3-cinemeta.strem.io/manifest.json"
private const val TORRENTIO_MANIFEST = "https://torrentio.strem.fun/manifest.json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddonsScreen(
    repository: AddonRepository,
    updater: AppUpdater,
) {
    val addonsFlow = remember(repository) { repository.observeAddons() }
    val addons by addonsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var showAddSheet by remember { mutableStateOf(false) }
    var draftUrl by remember { mutableStateOf("") }
    var installing by remember { mutableStateOf(false) }
    var installJob by remember { mutableStateOf<Job?>(null) }
    var installError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val dismissAddSheet: () -> Unit = {
        installJob?.cancel()
        installJob = null
        installing = false
        installError = null
        showAddSheet = false
    }

    val installAddon: (String) -> Unit = { rawUrl ->
        if (installJob?.isActive != true) {
            installError = null
            installing = true
            installJob = scope.launch {
                try {
                    repository.install(rawUrl)
                    draftUrl = ""
                    installing = false
                    showAddSheet = false
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    installError = error.message ?: "Không thêm được addon"
                    installing = false
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Addon",
                style = MaterialTheme.typography.headlineMedium,
                color = Ivory,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    installError = null
                    showAddSheet = true
                },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, Tungsten),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Tungsten),
            ) {
                Text("+ Thêm", style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(
            "Nguồn catalog, stream và phụ đề",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        actionError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (addons.isEmpty()) {
                item {
                    EmptyHint("Chưa có addon nào. Thêm Cinemeta hoặc URL addon của bạn.")
                }
            }
            itemsIndexed(addons, key = { _, addon -> addon.baseUrl }) { index, addon ->
                val colorIndex = index % addonTileColors.size
                AddonRow(
                    addon = addon,
                    tileColor = addonTileColors[colorIndex],
                    letterColor = addonLetterColors[colorIndex],
                    canMoveUp = index > 0,
                    canMoveDown = index < addons.lastIndex,
                    onToggle = { enabled ->
                        scope.launch {
                            actionError = null
                            try {
                                repository.setEnabled(addon.baseUrl, enabled)
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (error: Exception) {
                                actionError = error.message ?: "Không cập nhật được addon"
                            }
                        }
                    },
                    onMoveUp = {
                        scope.launch {
                            actionError = null
                            try {
                                repository.move(addon.baseUrl, -1)
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (error: Exception) {
                                actionError = error.message ?: "Không sắp xếp được addon"
                            }
                        }
                    },
                    onMoveDown = {
                        scope.launch {
                            actionError = null
                            try {
                                repository.move(addon.baseUrl, 1)
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (error: Exception) {
                                actionError = error.message ?: "Không sắp xếp được addon"
                            }
                        }
                    },
                    onRemove = {
                        scope.launch {
                            actionError = null
                            try {
                                repository.remove(addon.baseUrl)
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (error: Exception) {
                                actionError = error.message ?: "Không xóa được addon"
                            }
                        }
                    },
                )
            }
            item {
                AppUpdateCard(updater)
            }
            item {
                SyncRow()
            }
            item {
                Text(
                    "Dùng mũi tên để sắp thứ tự ưu tiên nguồn",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = dismissAddSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Surface,
            contentColor = Ivory,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Thêm addon", style = MaterialTheme.typography.titleLarge, color = Ivory)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dán URL manifest của addon Stremio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { draftUrl = CINEMETA_MANIFEST },
                        enabled = !installing,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, Border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory),
                    ) {
                        Text("Cinemeta", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { draftUrl = TORRENTIO_MANIFEST },
                        enabled = !installing,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, Border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory),
                    ) {
                        Text("Torrentio", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    singleLine = true,
                    enabled = !installing,
                    placeholder = { Text("https://…/manifest.json", color = Muted) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Tungsten,
                        unfocusedBorderColor = Border,
                        cursorColor = Tungsten,
                        focusedTextColor = Ivory,
                        unfocusedTextColor = Ivory,
                        focusedContainerColor = Elevated,
                        unfocusedContainerColor = Elevated,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Với TorBox, dán URL Torrentio đã cấu hình TorBox (URL không có manifest.json cũng được).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
                installError?.let { message ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { installAddon(draftUrl.trim()) },
                    enabled = draftUrl.isNotBlank() && !installing,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Tungsten,
                        contentColor = Ink,
                        disabledContainerColor = Elevated,
                        disabledContentColor = Muted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (installing) "Đang kiểm tra manifest…" else "Thêm addon",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddonRow(
    addon: InstalledAddon,
    tileColor: Color,
    letterColor: Color,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val name = addon.displayName
    val description = addon.manifest.description.ifBlank { "v${addon.manifest.version}" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Đưa lên",
                    tint = if (canMoveUp) Muted else Border,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Đưa xuống",
                    tint = if (canMoveDown) Muted else Border,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tileColor)
                .border(1.dp, Ivory.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.firstOrNull()?.uppercase() ?: "A",
                color = letterColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = Ivory,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 2,
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Xóa addon",
                tint = Muted,
                modifier = Modifier.size(18.dp),
            )
        }
        Switch(
            checked = addon.enabled,
            onCheckedChange = onToggle,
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

@Composable
private fun SyncRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF12171E))
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF332719))
                .border(1.dp, Ivory.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = null,
                tint = Tungsten,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Đồng bộ tài khoản Stremio",
                style = MaterialTheme.typography.titleSmall,
                color = Ivory,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Mang addon, thư viện sang máy khác · sắp có",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Switch(
            checked = false,
            onCheckedChange = null,
            enabled = false,
            colors = SwitchDefaults.colors(
                disabledCheckedThumbColor = Muted,
                disabledUncheckedThumbColor = Muted,
                disabledUncheckedTrackColor = Elevated,
                disabledUncheckedBorderColor = Border,
            ),
        )
    }
}
