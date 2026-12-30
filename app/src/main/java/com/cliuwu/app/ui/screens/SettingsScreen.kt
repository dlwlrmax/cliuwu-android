package com.cliuwu.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.BuildConfig
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.update.AppUpdater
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

            item { SettingsHeading("Ngôn ngữ phụ đề ưu tiên") }
            items(SettingsOptions.subtitleLanguages, key = { it.code }) { option ->
                val selected = option.code.equals(subtitleLanguage, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRing(RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch { preferences.setSubtitleLanguage(option.code) }
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = {
                            scope.launch { preferences.setSubtitleLanguage(option.code) }
                        },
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
