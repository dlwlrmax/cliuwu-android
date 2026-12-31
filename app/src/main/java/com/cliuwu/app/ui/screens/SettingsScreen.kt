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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cliuwu.app.BuildConfig
import com.cliuwu.app.data.account.StremioAccountClient
import com.cliuwu.app.data.account.StremioSyncRepository
import com.cliuwu.app.data.account.StremioSyncTarget
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.data.update.AppUpdater
import com.cliuwu.app.player.MpvConfig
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
    accountClient: StremioAccountClient,
    syncRepository: StremioSyncRepository,
    syncTarget: StremioSyncTarget,
    libraryRepository: LibraryRepository,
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
    val hardwareDecoding by preferences.hardwareDecoding.collectAsStateWithLifecycle(
        initialValue = true,
    )
    val stremioAuthKey by preferences.stremioAuthKey.collectAsStateWithLifecycle(initialValue = "")
    val stremioEmail by preferences.stremioEmail.collectAsStateWithLifecycle(initialValue = "")
    val stremioName by preferences.stremioDisplayName.collectAsStateWithLifecycle(initialValue = "")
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
                SettingsToggleRow(
                    label = "Tự động phát tập tiếp theo",
                    description = "Tự chuyển tập khi hết phim, ưu tiên cùng binge group",
                    checked = autoPlayNext,
                    onToggle = { scope.launch { preferences.toggleAutoPlayNext() } },
                )
            }

            item {
                SettingsToggleRow(
                    label = "Giải mã phần cứng",
                    description = "Tắt nếu video bị crash hoặc mất hình trên máy này",
                    checked = hardwareDecoding,
                    onToggle = { scope.launch { preferences.toggleHardwareDecoding() } },
                )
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
            item {
                SettingsChoiceRow(
                    label = "Chọn ngôn ngữ",
                    choices = SettingsOptions.subtitleLanguages.map {
                        SettingsChoice(value = it.code, label = it.label)
                    },
                    selectedValue = subtitleLanguage,
                    onSelect = { code ->
                        scope.launch { preferences.setSubtitleLanguage(code) }
                    },
                )
            }

            item { SettingsHeading("Hiển thị phụ đề") }
            item { SubtitlePreviewCard(subtitleStyle) }
            item {
                SettingsStepperRow(
                    label = "Cỡ chữ",
                    valueText = subtitleStyle.fontSize.toString(),
                    decreaseEnabled = subtitleStyle.fontSize > 30,
                    increaseEnabled = subtitleStyle.fontSize < 80,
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
                    decreaseEnabled = subtitleStyle.outlineSize > 0.0,
                    increaseEnabled = subtitleStyle.outlineSize < 8.0,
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
                    decreaseEnabled = subtitleStyle.position > 10,
                    increaseEnabled = subtitleStyle.position < 100,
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
                    onToggle = { scope.launch { preferences.toggleSubtitleBold() } },
                )
            }
            item {
                SettingsToggleRow(
                    label = "In nghiêng",
                    description = "Chữ phụ đề nghiêng",
                    checked = subtitleStyle.italic,
                    onToggle = { scope.launch { preferences.toggleSubtitleItalic() } },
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
                            .clickable(role = Role.Button, onClick = onOpenAddons)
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

            item { SettingsHeading("Tài khoản Stremio") }
            item {
                StremioAccountSection(
                    accountClient = accountClient,
                    syncRepository = syncRepository,
                    syncTarget = syncTarget,
                    authKey = stremioAuthKey,
                    email = stremioEmail,
                    displayName = stremioName,
                    onSession = { session -> preferences.setStremioSession(session) },
                    onLogout = { preferences.clearStremioSession() },
                )
            }

            item { SettingsHeading("Dữ liệu xem") }
            item {
                ClearWatchDataRow(
                    onClear = {
                        libraryRepository.clearWatchData()
                        preferences.clearResumePositions()
                    },
                )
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
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRing(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { onToggle() },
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
    decreaseEnabled: Boolean = true,
    increaseEnabled: Boolean = true,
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
            enabled = decreaseEnabled,
            modifier = Modifier.focusRing(RoundedCornerShape(50)),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Giảm $label")
        }
        IconButton(
            onClick = onIncrease,
            enabled = increaseEnabled,
            modifier = Modifier.focusRing(RoundedCornerShape(50)),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tăng $label")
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
            val scope = rememberCoroutineScope()
            choices.forEach { choice ->
                val selected = choice.value.equals(selectedValue, ignoreCase = true)
                val requester = androidx.compose.runtime.remember { BringIntoViewRequester() }
                LaunchedEffect(selected) {
                    if (selected) requester.bringIntoView()
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) Tungsten else Elevated,
                    border = BorderStroke(1.dp, if (selected) Tungsten else Border),
                    modifier = Modifier
                        .bringIntoViewRequester(requester)
                        .onFocusChanged { state ->
                            if (state.isFocused) scope.launch { requester.bringIntoView() }
                        }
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
    val family = previewFontFamily(style.fontFamily, androidx.compose.ui.platform.LocalContext.current.assets)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF2B3038),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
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

private fun previewFontFamily(name: String, assets: android.content.res.AssetManager): FontFamily = when (MpvConfig.normalizeFontFamily(name)) {
    "serif" -> FontFamily.Serif
    "monospace" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    "sans-serif" -> FontFamily.SansSerif
    "itim" -> FontFamily(Typeface.createFromAsset(assets, "fonts/Itim-Regular.ttf"))
    else -> FontFamily(Typeface.create(name, Typeface.NORMAL))
}


@Composable
private fun StremioAccountSection(
    accountClient: StremioAccountClient,
    syncRepository: StremioSyncRepository,
    syncTarget: StremioSyncTarget,
    authKey: String,
    email: String,
    displayName: String,
    onSession: suspend (com.cliuwu.app.data.account.StremioSession) -> Unit,
    onLogout: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (authKey.isBlank()) {
        var emailInput by rememberSaveable { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var tokenInput by remember { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .focusRing(RoundedCornerShape(12.dp))
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Đăng nhập để đồng bộ addon và thư viện. Thông tin đăng nhập chỉ dùng để lấy Auth Key và không được gửi đi đâu khác.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = { Text("Email Stremio") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = { Text("Mật khẩu") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && emailInput.isNotBlank() && passwordInput.isNotBlank(),
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
                onClick = {
                    busy = true
                    message = "Đang đăng nhập…"
                    scope.launch {
                        try {
                            val session = accountClient.login(emailInput, passwordInput)
                            onSession(session)
                            passwordInput = ""
                            message = "Đã đăng nhập."
                        } catch (error: Exception) {
                            message = error.message ?: "Đăng nhập thất bại"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Đăng nhập") }
            Text("Hoặc dán Auth Key có sẵn:", style = MaterialTheme.typography.bodySmall, color = Muted)
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Auth Key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && tokenInput.isNotBlank(),
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
                onClick = {
                    busy = true
                    message = "Đang kiểm tra Auth Key…"
                    scope.launch {
                        try {
                            val session = accountClient.loginWithToken(tokenInput)
                            onSession(session)
                            tokenInput = ""
                            message = "Đã đăng nhập."
                        } catch (error: Exception) {
                            message = error.message ?: "Auth Key không hợp lệ"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Dùng Auth Key") }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .focusRing(RoundedCornerShape(12.dp))
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                displayName.ifBlank { email.ifBlank { "Tài khoản Stremio" } },
                color = Ivory,
            )
            if (email.isNotBlank()) {
                Text(email, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Button(
                enabled = !busy,
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
                onClick = {
                    busy = true
                    message = "Đang đồng bộ addon…"
                    scope.launch {
                        try {
                            val summary = syncRepository.syncAddons(authKey, syncTarget)
                            message = "Addon: thêm ${summary.succeeded}, đã có ${summary.skipped}, lỗi ${summary.failed}"
                        } catch (error: Exception) {
                            message = error.message ?: "Đồng bộ addon thất bại"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Đồng bộ addon") }
            Button(
                enabled = !busy,
                modifier = Modifier.focusRing(RoundedCornerShape(50)),
                onClick = {
                    busy = true
                    message = "Đang đồng bộ thư viện…"
                    scope.launch {
                        try {
                            val summary = syncRepository.syncLibrary(authKey, syncTarget)
                            message = "Thư viện: cập nhật ${summary.succeeded}, lỗi ${summary.failed}"
                        } catch (error: Exception) {
                            message = error.message ?: "Đồng bộ thư viện thất bại"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Đồng bộ thư viện") }
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            onLogout()
                            message = null
                        } catch (error: Exception) {
                            message = error.message ?: "Đăng xuất thất bại"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Đăng xuất") }
        }
    }
    message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = Tungsten)
    }
}

@Composable
private fun ClearWatchDataRow(onClear: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            modifier = Modifier.focusRing(RoundedCornerShape(50)),
            onClick = { confirm = true },
        ) { Text("Xoá lịch sử xem và tiến độ") }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Xoá dữ liệu xem?") },
            text = { Text("Sẽ xoá lịch sử xem, tiến độ tiếp tục xem và vị trí đã lưu. Không ảnh hưởng addon hay yêu thích.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    scope.launch {
                        try {
                            onClear()
                            message = "Đã xoá dữ liệu xem."
                        } catch (error: Exception) {
                            message = error.message ?: "Xoá dữ liệu thất bại"
                        }
                    }
                }) { Text("Xoá") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Huỷ") }
            },
        )
    }
}

private fun previewColor(hex: String): Color =
    Color(SettingsOptions.subtitlePreviewColorArgb(hex))
