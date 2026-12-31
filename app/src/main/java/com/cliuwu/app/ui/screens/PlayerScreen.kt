package com.cliuwu.app.ui.screens

import com.cliuwu.app.ui.playerOrientation

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.SurfaceHolder
import android.util.Log
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cliuwu.app.player.MpvCustomizationStore
import com.cliuwu.app.data.formatTime
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.PlaybackLibrary
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.player.MpvPlayerEngine
import com.cliuwu.app.player.PlayerTrack
import com.cliuwu.app.player.formatSpeed
import com.cliuwu.app.ui.PlayerKeyCommand
import com.cliuwu.app.ui.PlayerViewModel
import com.cliuwu.app.ui.playerKeyCommand
import kotlinx.coroutines.flow.StateFlow
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    selection: PlaybackSelection?,
    catalog: CatalogRepository,
    preferences: AppPreferences,
    resumeStore: ResumePositionStore,
    library: PlaybackLibrary,
    onBack: () -> Unit,
) {
    if (selection == null) {
        BackHandler(onBack = onBack)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Ink),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(6.dp)
                    .focusRing(CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Ivory)
            }
            EmptyHint(
                text = "Chưa chọn nguồn phát. Quay lại trang phim để chọn nguồn.",
                modifier = Modifier.align(Alignment.Center),
            )
        }
        return
    }

    val context = LocalContext.current
    val appContext = context.applicationContext
    val viewModel: PlayerViewModel = viewModel(
        key = "player:${selection.mediaType}:${selection.videoId}",
        factory = PlayerViewModel.factory(
            selection = selection,
            catalog = catalog,
            preferences = preferences,
            resumeStore = resumeStore,
            library = library,
            engineFactory = { MpvPlayerEngine(appContext) },
        ),
    )

    val activeSelection by viewModel.activeSelection.collectAsStateWithLifecycle()
    val state by viewModel.engineState.collectAsStateWithLifecycle()
    val subtitleCount by viewModel.subtitleCount.collectAsStateWithLifecycle()
    val subtitleErrorCount by viewModel.subtitleErrorCount.collectAsStateWithLifecycle()
    val subtitlesLoading by viewModel.subtitlesLoading.collectAsStateWithLifecycle()
    val nextEpisodeLoading by viewModel.nextEpisodeLoading.collectAsStateWithLifecycle()
    val nextEpisodeError by viewModel.nextEpisodeError.collectAsStateWithLifecycle()
    val view = LocalView.current
    val activity = findActivity(view.context)
    val configuration = LocalConfiguration.current
    val isTelevision = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var openSheet by rememberSaveable { mutableStateOf<PlayerSheet?>(null) }
    var pendingMpvImport by remember { mutableStateOf<Pair<ConfigImportKind, Uri>?>(null) }
    var mpvPickerError by remember { mutableStateOf<String?>(null) }
    val mpvScriptPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingMpvImport = ConfigImportKind.SCRIPT to uri
    }
    val mpvShaderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingMpvImport = ConfigImportKind.SHADER to uri
    }
    val launchMpvPicker: (ConfigImportKind) -> Unit = { kind ->
        runCatching {
            if (kind == ConfigImportKind.SCRIPT) {
                mpvScriptPicker.launch(arrayOf("*/*"))
            } else {
                mpvShaderPicker.launch(arrayOf("*/*"))
            }
        }.onFailure {
            mpvPickerError = "Thiết bị không có trình chọn tệp"
        }
    }
    LaunchedEffect(activity, fullscreen, isTelevision) {
        activity?.requestedOrientation = playerOrientation(isTelevision, fullscreen)
    }
    DisposableEffect(activity, view) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    DisposableEffect(activity, fullscreen, view) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (fullscreen) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }
    DisposableEffect(activity, state.ready, state.paused, state.ended) {
        val window = activity?.window
        val keepScreenOn = state.ready && !state.paused && !state.ended
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val handleBack = {
        if (fullscreen) {
            fullscreen = false
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            viewModel.onBack()
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(activeSelection.videoId) {
        withFrameNanos { }
        try {
            focusRequester.requestFocus()
        } catch (error: IllegalStateException) {
            Log.w("PlayerScreen", "Unable to focus player root", error)
        }
    }
    val pressedKeys = remember { mutableSetOf<Int>() }
    var playerRootFocused by remember { mutableStateOf(false) }
    val handlePlayerKey: (KeyEvent) -> Boolean = { event ->
        val command = playerKeyCommand(event.keyCode, playerRootFocused = playerRootFocused)
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (command == PlayerKeyCommand.NONE) {
                    false
                } else {
                    val shouldAct = event.repeatCount == 0 ||
                        command == PlayerKeyCommand.SEEK_BACK ||
                        command == PlayerKeyCommand.SEEK_FORWARD
                    if (shouldAct) {
                        when (command) {
                            PlayerKeyCommand.TOGGLE_PLAY -> viewModel.togglePlay()
                            PlayerKeyCommand.PLAY -> viewModel.play()
                            PlayerKeyCommand.PAUSE -> viewModel.pause()
                            PlayerKeyCommand.SEEK_BACK -> viewModel.seekBy(-10.0)
                            PlayerKeyCommand.SEEK_FORWARD -> viewModel.seekBy(10.0)
                            PlayerKeyCommand.NONE -> Unit
                        }
                    }
                    pressedKeys += event.keyCode
                    true
                }
            }
            KeyEvent.ACTION_UP -> pressedKeys.remove(event.keyCode)
            else -> pressedKeys.contains(event.keyCode)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .onFocusChanged { playerRootFocused = it.isFocused }
            .onKeyEvent { event -> handlePlayerKey(event.nativeKeyEvent) }
            .focusable(),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context -> PlayerSurfaceView(context, viewModel) },
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = handleBack,
                modifier = Modifier.focusRing(CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = activeSelection.mediaTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(activeSelection.episodeLabel, activeSelection.stream.addonName)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { openSheet = PlayerSheet.SETTINGS },
                modifier = Modifier.focusRing(CircleShape),
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn phát", tint = Ivory)
            }
        }

        if (state.errorMessage != null) {
            PlayerErrorOverlay(
                message = state.errorMessage.orEmpty(),
                canRetry = viewModel.canRetry,
                onRetry = viewModel::retry,
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (!state.ready) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = Tungsten)
                Text(
                    text = if (state.buffering) "Đang tải video…" else "Đang chuẩn bị trình phát…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ivory,
                )
            }
        }

        if (state.ready) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ControlCircle(size = 48.dp) {
                    IconButton(
                        onClick = { viewModel.seekBy(-10.0) },
                        modifier = Modifier
                            .size(48.dp)
                            .focusRing(CircleShape),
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
                        onClick = viewModel::togglePlay,
                        modifier = Modifier
                            .size(64.dp)
                            .focusRing(CircleShape),
                    ) {
                        Icon(
                            imageVector = when {
                                state.ended -> Icons.Rounded.PlayArrow
                                state.paused -> Icons.Rounded.PlayArrow
                                else -> Icons.Rounded.Pause
                            },
                            contentDescription = when {
                                state.ended -> "Phát lại"
                                state.paused -> "Phát"
                                else -> "Tạm dừng"
                            },
                            tint = Ivory,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                ControlCircle(size = 48.dp) {
                    IconButton(
                        onClick = { viewModel.seekBy(10.0) },
                        modifier = Modifier
                            .size(48.dp)
                            .focusRing(CircleShape),
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Tiến 10 giây", tint = Ivory)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Ink.copy(alpha = 0.72f))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            PlayerTimeline(
                positionSeconds = viewModel.positionSeconds,
                durationSeconds = state.durationSeconds,
                enabled = state.ready && !state.ended,
                onSeek = viewModel::seekToFraction,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = viewModel::togglePlay,
                    enabled = state.ready,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(
                        imageVector = if (state.paused || state.ended) {
                            Icons.Rounded.PlayArrow
                        } else {
                            Icons.Rounded.Pause
                        },
                        contentDescription = if (state.paused || state.ended) "Phát" else "Tạm dừng",
                        tint = Ivory,
                    )
                }
                IconButton(
                    onClick = viewModel::playNextEpisode,
                    enabled = activeSelection.nextEpisodes.isNotEmpty() && !nextEpisodeLoading,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    if (nextEpisodeLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Ivory,
                        )
                    } else {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Tập tiếp theo",
                            tint = if (activeSelection.nextEpisodes.isNotEmpty()) Ivory else Muted,
                        )
                    }
                }
                IconButton(
                    onClick = { openSheet = PlayerSheet.VOLUME },
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Âm lượng", tint = Ivory)
                }
                Spacer(Modifier.width(8.dp))
                val subtitleLabel = if (state.subtitleTracks.isNotEmpty()) {
                    "CC ${state.subtitleTracks.size}"
                } else {
                    "CC"
                }
                TextButton(
                    onClick = { openSheet = PlayerSheet.SUBTITLES },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.focusRing(RoundedCornerShape(50)),
                ) {
                    Text(
                        text = subtitleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Ivory,
                    )
                }
                TextButton(
                    onClick = { openSheet = PlayerSheet.SPEED },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.focusRing(RoundedCornerShape(50)),
                ) {
                    Text(
                        text = formatSpeed(state.speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = Ivory,
                    )
                }
                IconButton(
                    onClick = { openSheet = PlayerSheet.AUDIO },
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = "Âm thanh", tint = Ivory)
                }
                IconButton(
                    onClick = { fullscreen = !fullscreen },
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(
                        imageVector = if (fullscreen) {
                            Icons.Rounded.FullscreenExit
                        } else {
                            Icons.Rounded.Fullscreen
                        },
                        contentDescription = if (fullscreen) "Thoát toàn màn hình" else "Toàn màn hình",
                        tint = Ivory,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Ink.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Column {
                    Text(
                        text = activeSelection.stream.displayTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            subtitlesLoading -> "Đang tải phụ đề…"
                            subtitleErrorCount > 0 && subtitleCount > 0 ->
                                "$subtitleCount phụ đề · $subtitleErrorCount nguồn lỗi"
                            subtitleErrorCount > 0 -> "Không tải được phụ đề"
                            subtitleCount > 0 -> "$subtitleCount phụ đề"
                            else -> "Không có phụ đề"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    nextEpisodeError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = Tungsten,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        openSheet?.let { sheet ->
            when (sheet) {
                PlayerSheet.SUBTITLES -> TrackPickerSheet(
                    title = "Phụ đề",
                    tracks = state.subtitleTracks,
                    selectedId = state.selectedSubtitleId,
                    allowOff = true,
                    emptyText = "Chưa có phụ đề.",
                    onSelect = { id ->
                        viewModel.selectSubtitleTrack(id)
                        openSheet = null
                    },
                    onDismiss = { openSheet = null },
                )
                PlayerSheet.AUDIO -> TrackPickerSheet(
                    title = "Âm thanh",
                    tracks = state.audioTracks,
                    selectedId = state.selectedAudioId,
                    allowOff = false,
                    emptyText = "Chưa có thông tin âm thanh.",
                    onSelect = { id ->
                        id?.let(viewModel::selectAudioTrack)
                        openSheet = null
                    },
                    onDismiss = { openSheet = null },
                )
                PlayerSheet.SPEED -> SpeedSheet(
                    currentSpeed = state.speed,
                    onSelect = { speed ->
                        viewModel.setSpeed(speed)
                        openSheet = null
                    },
                    onDismiss = { openSheet = null },
                )
                PlayerSheet.SETTINGS -> PlayerMenuSheet(
                    selection = activeSelection,
                    onSubtitles = { openSheet = PlayerSheet.SUBTITLES },
                    onAudio = { openSheet = PlayerSheet.AUDIO },
                    onSpeed = { openSheet = PlayerSheet.SPEED },
                    onVolume = { openSheet = PlayerSheet.VOLUME },
                    onMpvConfig = { openSheet = PlayerSheet.MPV_CONFIG },
                    onDismiss = { openSheet = null },
                )
                PlayerSheet.VOLUME -> VolumeSheet(
                    context = context,
                    onDismiss = { openSheet = null },
                )
                PlayerSheet.MPV_CONFIG -> MpvConfigSheet(
                    context = context,
                    pendingImport = pendingMpvImport,
                    onImportHandled = { pendingMpvImport = null },
                    pickerError = mpvPickerError,
                    onPickerErrorHandled = { mpvPickerError = null },
                    onPickImport = launchMpvPicker,
                    onDismiss = { openSheet = null },
                )
            }
        }
    }
}

private enum class PlayerSheet { SUBTITLES, AUDIO, SPEED, SETTINGS, VOLUME, MPV_CONFIG }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackPickerSheet(
    title: String,
    tracks: List<PlayerTrack>,
    selectedId: Int?,
    allowOff: Boolean,
    emptyText: String,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            SheetTitle(title = title, onDismiss = onDismiss)
            if (allowOff) {
                SheetAction(
                    label = "Tắt phụ đề",
                    selected = selectedId == null,
                    onClick = { onSelect(null) },
                )
            }
            if (tracks.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                tracks.forEach { track ->
                    SheetAction(
                        label = track.displayLabel,
                        selected = track.id == selectedId,
                        onClick = { onSelect(track.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSheet(
    currentSpeed: Double,
    onSelect: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            SheetTitle(title = "Tốc độ phát", onDismiss = onDismiss)
            for (option in PLAYBACK_SPEEDS) {
                SheetAction(
                    label = formatSpeed(option),
                    selected = abs(currentSpeed - option) < 0.01,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerMenuSheet(
    selection: PlaybackSelection,
    onSubtitles: () -> Unit,
    onAudio: () -> Unit,
    onSpeed: () -> Unit,
    onVolume: () -> Unit,
    onMpvConfig: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            SheetTitle(title = "Tùy chọn phát", onDismiss = onDismiss)
            Text(
                text = selection.stream.displayTitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            SheetAction(label = "Phụ đề", selected = false, onClick = onSubtitles)
            SheetAction(label = "Âm thanh", selected = false, onClick = onAudio)
            SheetAction(label = "Tốc độ phát", selected = false, onClick = onSpeed)
            SheetAction(label = "Âm lượng", selected = false, onClick = onVolume)
            SheetAction(label = "Cấu hình mpv", selected = false, onClick = onMpvConfig)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MpvConfigSheet(
    context: Context,
    pendingImport: Pair<ConfigImportKind, Uri>?,
    onImportHandled: () -> Unit,
    pickerError: String?,
    onPickerErrorHandled: () -> Unit,
    onPickImport: (ConfigImportKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val appContext = context.applicationContext
    val store = remember(appContext) { MpvCustomizationStore(appContext.filesDir) }
    val scope = rememberCoroutineScope()
    var mpvConf by remember { mutableStateOf("") }
    var inputConf by remember { mutableStateOf("") }
    var scripts by remember(store) { mutableStateOf<List<String>>(emptyList()) }
    var shaders by remember(store) { mutableStateOf<List<String>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmKind by rememberSaveable { mutableStateOf<ConfigImportKind?>(null) }

    LaunchedEffect(store) {
        try {
            val data = withContext(Dispatchers.IO) {
                MpvConfigSheetData(
                    mpvConf = store.readMpvConf(),
                    inputConf = store.readInputConf(),
                    scripts = store.listScripts(),
                    shaders = store.listShaders(),
                )
            }
            scripts = data.scripts
            shaders = data.shaders
            if (!loaded) {
                mpvConf = data.mpvConf
                inputConf = data.inputConf
                loaded = true
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            status = error.message ?: "Không đọc được cấu hình mpv"
        }
    }

    fun refreshFiles(kind: ConfigImportKind) {
        scope.launch {
            try {
                val (newScripts, newShaders) = withContext(Dispatchers.IO) {
                    store.listScripts() to store.listShaders()
                }
                scripts = newScripts
                shaders = newShaders
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                status = error.message ?: "Không đọc được danh sách tệp"
            }
        }
    }

    fun importUri(kind: ConfigImportKind, uri: Uri) {
        scope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    val name = documentName(appContext, uri)
                    val stream = appContext.contentResolver.openInputStream(uri)
                        ?: error("Không đọc được tệp")
                    stream.use { input ->
                        when (kind) {
                            ConfigImportKind.SCRIPT -> store.importScript(name, input).name
                            ConfigImportKind.SHADER -> store.importShader(name, input).name
                        }
                    }
                }
                val (newScripts, newShaders) = withContext(Dispatchers.IO) {
                    store.listScripts() to store.listShaders()
                }
                scripts = newScripts
                shaders = newShaders
                status = when (kind) {
                    ConfigImportKind.SCRIPT -> "Đã nhập script: $imported"
                    ConfigImportKind.SHADER -> "Đã nhập shader: $imported"
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                status = error.message ?: "Không nhập được tệp"
            }
        }
    }

    LaunchedEffect(pendingImport) {
        val request = pendingImport ?: return@LaunchedEffect
        onImportHandled()
        importUri(request.first, request.second)
    }
    LaunchedEffect(pickerError) {
        val message = pickerError ?: return@LaunchedEffect
        status = message
        onPickerErrorHandled()
    }

    confirmKind?.let { kind ->
        AlertDialog(
            onDismissRequest = { confirmKind = null },
            title = { Text("Chỉ nhập tệp tin cậy") },
            text = {
                Text(
                    when (kind) {
                        ConfigImportKind.SCRIPT ->
                            "Script Lua chạy mã trong ứng dụng và có thể đọc dữ liệu ứng dụng. Chỉ nhập script từ nguồn bạn tin cậy."
                        ConfigImportKind.SHADER ->
                            "Shader GLSL được nạp trực tiếp vào libmpv. Chỉ nhập shader từ nguồn bạn tin cậy."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmKind = null
                        onPickImport(kind)
                    },
                ) { Text("Tiếp tục") }
            },
            dismissButton = {
                TextButton(onClick = { confirmKind = null }) { Text("Huỷ") }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTitle(title = "Cấu hình mpv", onDismiss = onDismiss)
            Text(
                text = "Tuỳ chọn mpv được lưu trong ứng dụng và áp dụng khi mở lại trình phát.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            OutlinedTextField(
                value = mpvConf,
                onValueChange = { mpvConf = it },
                enabled = loaded,
                label = { Text("mpv.conf") },
                placeholder = { Text("Ví dụ: cache=yes\nhwdec=auto-safe") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = inputConf,
                onValueChange = { inputConf = it },
                enabled = loaded,
                label = { Text("input.conf") },
                placeholder = { Text("Phím tắt mpv (tuỳ chọn)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Cảnh báo: input.conf và script Lua có thể chạy lệnh trong ứng dụng; chỉ dùng tệp từ nguồn tin cậy.",
                style = MaterialTheme.typography.bodySmall,
                color = Tungsten,
            )
            Button(
                enabled = loaded,
                onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                store.writeConfigs(mpvConf, inputConf)
                            }
                            status = "Đã lưu cấu hình mpv"
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            status = error.message ?: "Không lưu được cấu hình"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().focusRing(RoundedCornerShape(12.dp)),
            ) {
                Text("Lưu cấu hình")
            }

            ConfigFileSection(
                title = "Script Lua (.lua)",
                files = scripts,
                importLabel = "Nhập .lua",
                onImport = { confirmKind = ConfigImportKind.SCRIPT },
                onDelete = { name ->
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { store.deleteScript(name) }
                            val newScripts = withContext(Dispatchers.IO) { store.listScripts() }
                            scripts = newScripts
                            status = "Đã xoá script: $name"
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            status = error.message ?: "Không xoá được script"
                        }
                    }
                },
            )
            ConfigFileSection(
                title = "Shader GLSL (.glsl)",
                files = shaders,
                importLabel = "Nhập .glsl",
                onImport = { confirmKind = ConfigImportKind.SHADER },
                onDelete = { name ->
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { store.deleteShader(name) }
                            val newShaders = withContext(Dispatchers.IO) { store.listShaders() }
                            shaders = newShaders
                            status = "Đã xoá shader: $name"
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            status = error.message ?: "Không xoá được shader"
                        }
                    }
                },
            )

            status?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Tungsten,
                )
            }
        }
    }
}

private enum class ConfigImportKind { SCRIPT, SHADER }

private data class MpvConfigSheetData(
    val mpvConf: String,
    val inputConf: String,
    val scripts: List<String>,
    val shaders: List<String>,
)

@Composable
private fun ConfigFileSection(
    title: String,
    files: List<String>,
    importLabel: String,
    onImport: () -> Unit,
    onDelete: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Ivory,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onImport,
                modifier = Modifier.focusRing(RoundedCornerShape(12.dp)),
            ) {
                Text(importLabel)
            }
        }
        if (files.isEmpty()) {
            Text(
                text = "Chưa có tệp nào.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        } else {
            files.forEach { name ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onDelete(name) },
                        modifier = Modifier.focusRing(RoundedCornerShape(12.dp)),
                    ) {
                        Text("Xoá")
                    }
                }
            }
        }
    }
}

private fun documentName(context: Context, uri: Uri): String {
    var name: String? = null
    val cursor = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )
    if (cursor != null) {
        try {
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index)
            }
        } finally {
            cursor.close()
        }
    }
    return name?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "custom"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeSheet(context: Context, onDismiss: () -> Unit) {
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
    var volume by remember(audioManager) {
        mutableIntStateOf(audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0)
    }
    var volumeError by remember { mutableStateOf(false) }
    val observer = remember(audioManager) {
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val current = runCatching {
                    audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
                }.getOrNull()
                if (current != null) volume = current
            }
        }
    }
    DisposableEffect(context, observer, audioManager) {
        if (audioManager != null) {
            runCatching {
                context.contentResolver.registerContentObserver(
                    Settings.System.CONTENT_URI,
                    true,
                    observer,
                )
            }
        }
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            SheetTitle(title = "Âm lượng", onDismiss = onDismiss)
            if (audioManager == null || maxVolume <= 0) {
                Text(
                    text = "Không điều khiển được âm lượng trên thiết bị này.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Ivory,
                    )
                    Slider(
                        value = volume.toFloat(),
                        onValueChange = { raw ->
                            val next = raw.roundToInt().coerceIn(0, maxVolume)
                            val changed = runCatching {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                            }.isSuccess
                            volumeError = !changed
                            if (changed) volume = next
                        },
                        valueRange = 0f..maxVolume.toFloat(),
                        steps = (maxVolume - 1).coerceAtLeast(0),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Ivory,
                            activeTrackColor = Tungsten,
                            inactiveTrackColor = Ivory.copy(alpha = 0.22f),
                        ),
                    )
                    Text(
                        text = "$volume",
                        style = MaterialTheme.typography.labelMedium,
                        color = Ivory,
                    )
                }
                if (volumeError) {
                    Text(
                        text = "Không đổi được âm lượng trên thiết bị này.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Tungsten,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Ivory,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.focusRing(CircleShape)) {
            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Muted)
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .focusRing(RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) Tungsten else Ivory,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = "Đang chọn",
                tint = Tungsten,
            )
        }
    }
}

private val PLAYBACK_SPEEDS = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0)

@Composable
private fun PlayerTimeline(
    positionSeconds: StateFlow<Double>,
    durationSeconds: Double,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
) {
    val position by positionSeconds.collectAsStateWithLifecycle()
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val duration = durationSeconds
    val reportedFraction = if (duration > 0.0) {
        (position / duration).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val sliderFraction = draggingFraction ?: reportedFraction
    val elapsedSeconds = draggingFraction?.let { (duration * it).toInt() } ?: position.toInt()
    val remainingSeconds = (duration.toInt() - elapsedSeconds).coerceAtLeast(0)
    val focusManager = LocalFocusManager.current

    Slider(
        value = sliderFraction,
        onValueChange = { draggingFraction = it },
        onValueChangeFinished = {
            draggingFraction?.let(onSeek)
            draggingFraction = null
        },
        enabled = enabled && duration > 0.0,
        modifier = Modifier
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.DirectionUp || event.key == Key.DirectionDown)
                ) {
                    val direction = if (event.key == Key.DirectionUp) {
                        FocusDirection.Up
                    } else {
                        FocusDirection.Down
                    }
                    focusManager.moveFocus(direction)
                    true
                } else {
                    false
                }
            }
            .focusRing(RoundedCornerShape(50)),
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
            text = formatTime(elapsedSeconds),
            style = MaterialTheme.typography.labelSmall,
            color = Ivory,
            modifier = Modifier.width(50.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "-${formatTime(remainingSeconds)}",
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
    }
}

@Composable
private fun PlayerErrorOverlay(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(24.dp),
        shape = RoundedCornerShape(20.dp),
        color = Ink.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Ivory.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Ivory,
                textAlign = TextAlign.Center,
            )
            if (canRetry) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.focusRing(RoundedCornerShape(50)),
                ) {
                    Text("Thử lại")
                }
            }
        }
    }
}

private tailrec fun findActivity(context: Context?): Activity? = when (context) {
    null -> null
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}

@SuppressLint("ViewConstructor")
private class PlayerSurfaceView(
    context: Context,
    private val viewModel: PlayerViewModel,
) : SurfaceView(context), SurfaceHolder.Callback {
    private var callbacksRegistered = false

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!callbacksRegistered) {
            holder.addCallback(this)
            callbacksRegistered = true
        }
    }

    override fun onDetachedFromWindow() {
        viewModel.detachSurface()
        if (callbacksRegistered) {
            holder.removeCallback(this)
            callbacksRegistered = false
        }
        super.onDetachedFromWindow()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        viewModel.attachSurface(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        viewModel.setSurfaceSize(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        viewModel.detachSurface()
    }
}

@Composable
private fun ControlCircle(size: Dp, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Ink.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, Ivory.copy(alpha = 0.18f)),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
