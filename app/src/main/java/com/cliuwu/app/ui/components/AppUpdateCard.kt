package com.cliuwu.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cliuwu.app.data.update.AppUpdater
import com.cliuwu.app.data.update.AvailableUpdate
import com.cliuwu.app.data.update.UpdateCheck
import com.cliuwu.app.ui.theme.Border
import com.cliuwu.app.ui.theme.Elevated
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val UpdateErrorRed = Color(0xFFFF8A80)

@Composable
fun AppUpdateCard(
    updater: AppUpdater,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var available by remember { mutableStateOf<AvailableUpdate?>(null) }
    var downloadFile by remember { mutableStateOf<File?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var permissionHint by remember { mutableStateOf(false) }
    var checkJob by remember { mutableStateOf<Job?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    val checkForUpdate: () -> Unit = {
        if (checkJob?.isActive != true && !downloading) {
            checking = true
            errorMessage = null
            permissionHint = false
            checkJob = scope.launch {
                try {
                    when (val result = updater.checkForUpdate()) {
                        UpdateCheck.UpToDate -> {
                            available = null
                            downloadFile = null
                        }
                        is UpdateCheck.Available -> {
                            available = result.update
                            downloadFile = null
                        }
                    }
                    checked = true
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    errorMessage = error.message ?: "Không kiểm tra được bản cập nhật"
                } finally {
                    checking = false
                }
            }
        }
    }

    val downloadAndInstall: () -> Unit = {
        val update = available
        if (update != null && downloadJob?.isActive != true) {
            downloading = true
            progress = 0f
            errorMessage = null
            permissionHint = false
            downloadJob = scope.launch {
                try {
                    val file = updater.download(update) { downloaded, total ->
                        if (total > 0L) {
                            progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                    downloadFile = file
                    progress = 1f
                    if (updater.canRequestPackageInstalls()) {
                        updater.install(file)
                    } else {
                        permissionHint = true
                        openInstallSettings(updater) { errorMessage = it; permissionHint = false }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    errorMessage = error.message ?: "Không tải được bản cập nhật"
                } finally {
                    downloading = false
                }
            }
        }
    }

    LaunchedEffect(updater) {
        checkForUpdate()
    }

    DisposableEffect(updater) {
        onDispose {
            checkJob?.cancel()
            downloadJob?.cancel()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF12171E))
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF332719))
                    .border(1.dp, Ivory.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = Tungsten,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Cập nhật ứng dụng",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ivory,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Phiên bản hiện tại ${updater.currentVersion} · GitHub Releases",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            OutlinedButton(
                onClick = checkForUpdate,
                enabled = !checking && !downloading,
                shape = RoundedCornerShape(50),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, Border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Ivory),
            ) {
                Text(
                    text = if (checking) "Đang kiểm tra…" else "Kiểm tra",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        when {
            errorMessage != null -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = UpdateErrorRed,
                )
                if (available != null && downloadFile == null) {
                    Spacer(Modifier.height(8.dp))
                    UpdateActionButton(
                        text = "Thử lại",
                        enabled = !downloading,
                        onClick = downloadAndInstall,
                    )
                } else if (available != null && downloadFile != null) {
                    val update = available!!
                    val file = downloadFile!!
                    Spacer(Modifier.height(8.dp))
                    UpdateActionButton(
                        text = "Cài đặt v${update.versionName}",
                        enabled = true,
                        onClick = {
                            if (updater.canRequestPackageInstalls()) {
                                permissionHint = false
                                try {
                                    updater.install(file)
                                } catch (error: Exception) {
                                    errorMessage = error.message ?: "Không mở được trình cài đặt"
                                }
                            } else {
                                permissionHint = true
                                openInstallSettings(updater) { errorMessage = it; permissionHint = false }
                            }
                        },
                    )
                    if (permissionHint) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Bật “Cho phép cài ứng dụng từ nguồn này” cho cliuwu rồi bấm Cài đặt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                }
            }
            checking -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Đang kiểm tra bản mới trên GitHub…",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            available != null -> {
                val update = available!!
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Có bản v${update.versionName} · ${formatUpdateSize(update.sizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Tungsten,
                )
                if (update.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = update.releaseNotes.lineSequence().take(4).joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 4,
                    )
                }
                if (downloading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = Tungsten,
                        trackColor = Elevated,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Đang tải ${(progress * 100).toInt()}%…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                } else if (downloadFile != null) {
                    Spacer(Modifier.height(10.dp))
                    UpdateActionButton(
                        text = "Cài đặt v${update.versionName}",
                        enabled = true,
                        onClick = {
                            val file = downloadFile ?: return@UpdateActionButton
                            if (updater.canRequestPackageInstalls()) {
                                permissionHint = false
                                try {
                                    updater.install(file)
                                } catch (error: Exception) {
                                    errorMessage = error.message ?: "Không mở được trình cài đặt"
                                }
                            } else {
                                permissionHint = true
                                openInstallSettings(updater) { errorMessage = it; permissionHint = false }
                            }
                        },
                    )
                    if (permissionHint) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Bật “Cho phép cài ứng dụng từ nguồn này” cho cliuwu rồi bấm Cài đặt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                    UpdateActionButton(
                        text = "Tải & cài đặt",
                        enabled = true,
                        onClick = downloadAndInstall,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "APK được kiểm tra SHA-256 trước khi cài.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
            checked -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Đã là bản mới nhất.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
    }
}

private fun openInstallSettings(updater: AppUpdater, onError: (String) -> Unit) {
    try {
        updater.openInstallPermissionSettings()
    } catch (error: Exception) {
        onError(error.message ?: "Không mở được cài đặt nguồn không rõ")
    }
}

@Composable
private fun UpdateActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = Tungsten,
            contentColor = Ink,
            disabledContainerColor = Elevated,
            disabledContentColor = Muted,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

private fun formatUpdateSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
