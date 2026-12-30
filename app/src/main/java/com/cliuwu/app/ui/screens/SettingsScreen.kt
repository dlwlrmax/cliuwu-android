package com.cliuwu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.BuildConfig
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.update.AppUpdater
import com.cliuwu.app.player.SubtitleStyle
import com.cliuwu.app.player.formatSpeed
import com.cliuwu.app.ui.SettingsChoice
import com.cliuwu.app.ui.SettingsOptions
import com.cliuwu.app.ui.components.AppUpdateCard
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    updater: AppUpdater,
    onBack: () -> Unit,
    onOpenAddons: () -> Unit,
) {
    val autoPlayNext by preferences.autoPlayNext.collectAsStateWithLifecycle(initialValue = true)
    val subtitleLanguage by preferences.subtitleLanguage.collectAsStateWithLifecycle(
        initialValue = "vie",
    )
    val subtitleStyle by preferences.subtitleStyle.collectAsStateWithLifecycle(
        initialValue = SubtitleStyle(),
    )
    val defaultSpeed by preferences.defaultPlaybackSpeed.collectAsStateWithLifecycle(
        initialValue = 1.0,
    )
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Ivory,
                )
            }
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.headlineSmall,
                color = Ivory,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SettingsHeading("Phát lại") }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRing(RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch { preferences.setAutoPlayNext(!autoPlayNext) }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tự động phát tập tiếp theo", color = Ivory)
                        Text(
                            "Tự chuyển tập khi hết phim, ưu tiên cùng binge group",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Switch(
                        checked = autoPlayNext,
                        onCheckedChange = { enabled ->
                            scope.launch { preferences.setAutoPlayNext(enabled) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Ink, checkedTrackColor = Tungsten),
                    )
                }
            }

            item { SettingsHeading("Tốc độ phát mặc định") }
            item {
                SettingsChoiceRow(
                    label = "Tốc độ khi mở video",
                    choices = SettingsOptions.playbackSpeeds.map { speed ->
                        SettingsChoice(value = speed.toString(), label = formatSpeed(speed))
                    },
                    selectedValue = defaultSpeed.toString(),
                    onSelect = { value ->
                        value.toDoubleOrNull()?.let { speed ->
                            scope.launch { preferences.setDefaultPlaybackSpeed(speed) }
                        }
                    },
                )
            }

            item { SettingsHeading("Ngôn ngữ phụ đề ưu tiên") }
            items(SettingsOptions.subtitleLanguages, key = { it.code }) { option ->
                val selected = option.code.equals(subtitleLanguage, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRing(RoundedCornerShape(12.dp))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                scope.launch { preferences.setSubtitleLanguage(option.code) }
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = Tungsten,
                            unselectedColor = Muted,
                        ),
                    )
                    Text(
                        text = option.label,
                        color = if (selected) Tungsten else Ivory,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = option.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                    )
                }
            }

            item { SettingsHeading("Hiển thị phụ đề") }
            item { SubtitlePreviewCard(subtitleStyle) }
            item {
                SettingsStepperRow(
                    label = "Cỡ chữ",
                    valueText = subtitleStyle.fontSize.toString(),
                    onDecrease = {
                        scope.launch { preferences.adjustSubtitleFontSize(-5) }
                    },
                    onIncrease = {
                        scope.launch { preferences.adjustSubtitleFontSize(5) }
                    },
                )
            }
            item {
                SettingsChoiceRow(
                    label = "Kiểu chữ",
                    choices = SettingsOptions.subtitleFonts,
                    selectedValue = subtitleStyle.fontFamily,
                    onSelect = { font ->
                        scope.launch { preferences.setSubtitleFont(font) }
                    },
                )
            }
            item {
                SettingsChoiceRow(
                    label = "Màu chữ",
                    choices = SettingsOptions.subtitleColors,
                    selectedValue = subtitleStyle.color.uppercase(),
                    onSelect = { color ->
                        scope.launch { preferences.setSubtitleColor(color) }
                    },
                )
            }
            item {
                SettingsStepperRow(
                    label = "Độ dày viền",
                    valueText = String.format(java.util.Locale.US, "%.1f", subtitleStyle.outlineSize),
                    onDecrease = {
                        scope.launch { preferences.adjustSubtitleOutlineSize(-0.5) }
                    },
                    onIncrease = {
                        scope.launch { preferences.adjustSubtitleOutlineSize(0.5) }
                    },
                )
            }
            item {
                SettingsStepperRow(
                    label = "Vị trí dọc",
                    valueText = "${subtitleStyle.position}%",
                    onDecrease = {
                        scope.launch { preferences.adjustSubtitlePosition(-5) }
                    },
                    onIncrease = {
                        scope.launch { preferences.adjustSubtitlePosition(5) }
                    },
                )
            }
            item {
                SettingsToggleRow(
                    label = "In đậm",
                    description = "Chữ phụ đề đậm hơn",
                    checked = subtitleStyle.bold,
                    onCheckedChange = { enabled ->
                        scope.launch { preferences.setSubtitleBold(enabled) }
                    },
                )
            }
            item {
                SettingsToggleRow(
                    label = "In nghiêng",
                    description = "Chữ phụ đề nghiêng",
                    checked = subtitleStyle.italic,
                    onCheckedChange = { enabled ->
                        scope.launch { preferences.setSubtitleItalic(enabled) }
                    },
                )
            }

            item { SettingsHeading("Addon") }
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Elevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRing(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAddons)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quản lý addon", color = Ivory)
                            Text(
                                "Thêm, xoá, sắp xếp và bật/tắt nguồn nội dung",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Muted,
                        )
                    }
                }
            }

            item { SettingsHeading("Cập nhật ứng dụng") }
            item { AppUpdateCard(updater) }

            item { SettingsHeading("Thông tin") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("cliuwu ${BuildConfig.VERSION_NAME}", color = Ivory)
                    Text(
                        "Trình phát libmpv · cấu hình mpv nâng cao nằm trong Tuỳ chọn phát khi đang xem video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = Tungsten,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SettingsToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRing(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Ivory)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Tungsten,
            ),
        )
    }
}

@Composable
private fun SettingsStepperRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Ivory)
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall,
                color = Tungsten,
            )
        }
        IconButton(
            onClick = onDecrease,
            modifier = Modifier.focusRing(RoundedCornerShape(50)),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Giảm $label", tint = Ivory)
        }
        IconButton(
            onClick = onIncrease,
            modifier = Modifier.focusRing(RoundedCornerShape(50)),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tăng $label", tint = Ivory)
        }
    }
}

@Composable
private fun SettingsChoiceRow(
    label: String,
    choices: List<SettingsChoice>,
    selectedValue: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Ivory)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEach { choice ->
                val selected = choice.value.equals(selectedValue, ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) Tungsten else Elevated,
                    border = BorderStroke(1.dp, if (selected) Tungsten else Border),
                    modifier = Modifier
                        .focusRing(RoundedCornerShape(50))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelect(choice.value) },
                        ),
                ) {
                    Text(
                        text = choice.label,
                        color = if (selected) Ink else Ivory,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SubtitlePreviewCard(style: SubtitleStyle) {
    val family = when (style.fontFamily) {
        "serif" -> FontFamily.Serif
        "monospace" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black,
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val topPadding = SettingsOptions.subtitlePreviewTopInsetDp(style.position).dp
            val outline = (style.outlineSize.coerceIn(0.0, 8.0) * 0.6f)
            val baseModifier = Modifier.padding(top = topPadding)
            if (outline > 0f) {
                listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, -1 to 1, 1 to -1)
                    .forEach { (dx, dy) ->
                        Text(
                            text = "Phụ đề xem trước",
                            color = Color.Black,
                            fontFamily = family,
                            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                            fontSize = (style.fontSize * 0.45f).coerceIn(14f, 36f).sp,
                            lineHeight = (style.fontSize * 0.56f).coerceIn(18f, 46f).sp,
                            modifier = baseModifier.offset((dx * outline).dp, (dy * outline).dp),
                        )
                    }
            }
            Text(
                text = "Phụ đề xem trước",
                color = previewColor(style.color),
                fontFamily = family,
                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                fontSize = (style.fontSize * 0.45f).coerceIn(14f, 36f).sp,
                lineHeight = (style.fontSize * 0.56f).coerceIn(18f, 46f).sp,
                modifier = baseModifier,
            )
        }
    }
}

private fun previewColor(hex: String): Color = when (hex.uppercase(java.util.Locale.ROOT)) {
    "#FFFF66" -> Color(0xFFFFFF66)
    "#80D8FF" -> Color(0xFF80D8FF)
    "#B9F6CA" -> Color(0xFFB9F6CA)
    "#FFB3C7" -> Color(0xFFFFB3C7)
    else -> Color.White
}
