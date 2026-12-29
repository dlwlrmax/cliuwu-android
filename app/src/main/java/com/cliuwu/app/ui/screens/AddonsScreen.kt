package com.cliuwu.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cliuwu.app.data.AddonEntry
import com.cliuwu.app.data.MockCatalog
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddonsScreen() {
    var addons by remember { mutableStateOf(MockCatalog.addons) }
    var showAddSheet by remember { mutableStateOf(false) }
    var draftUrl by remember { mutableStateOf("") }
    var customCount by remember { mutableIntStateOf(0) }
    var syncEnabled by rememberSaveable { mutableStateOf(false) }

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
                onClick = { showAddSheet = true },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Tungsten),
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
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(addons, key = { _, addon -> addon.id }) { index, addon ->
                val colorIndex = index % addonTileColors.size
                AddonRow(
                    addon = addon,
                    tileColor = addonTileColors[colorIndex],
                    letterColor = addonLetterColors[colorIndex],
                    onToggle = {
                        addons = addons.map {
                            if (it.id == addon.id) it.copy(enabled = !it.enabled) else it
                        }
                    },
                )
            }
            item {
                SyncRow(
                    enabled = syncEnabled,
                    onToggle = { syncEnabled = it },
                )
            }
            item {
                Text(
                    "Kéo để sắp thứ tự ưu tiên nguồn",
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
            onDismissRequest = { showAddSheet = false },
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
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    singleLine = true,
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
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val index = customCount
                        val url = draftUrl.trim()
                        val name = url.substringAfterLast('/').substringBefore('?').ifBlank { "Addon ${index + 1}" }
                        addons = addons + AddonEntry(
                            id = "custom-$index",
                            initial = name.firstOrNull()?.uppercase() ?: "A",
                            name = name,
                            description = "Addon tuỳ chỉnh",
                            enabled = true,
                        )
                        customCount += 1
                        draftUrl = ""
                        showAddSheet = false
                    },
                    enabled = draftUrl.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Tungsten,
                        contentColor = Ink,
                        disabledContainerColor = Elevated,
                        disabledContentColor = Muted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Thêm addon", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AddonRow(
    addon: AddonEntry,
    tileColor: Color,
    letterColor: Color,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Kéo để sắp xếp",
            tint = Color(0xFF55606E),
            modifier = Modifier.size(22.dp),
        )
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
                text = addon.initial,
                color = letterColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = addon.name,
                style = MaterialTheme.typography.titleMedium,
                color = Ivory,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = addon.description,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = addon.enabled,
            onCheckedChange = { onToggle() },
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
private fun SyncRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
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
                "Mang addon, thư viện sang máy khác",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Switch(
            checked = enabled,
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
