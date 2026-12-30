package com.cliuwu.app.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.SurfaceHolder
import android.util.Log
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cliuwu.app.data.formatTime
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.PlaybackLibrary
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.player.MpvPlayerEngine
import com.cliuwu.app.ui.PlayerKeyCommand
import com.cliuwu.app.ui.PlayerViewModel
import com.cliuwu.app.ui.playerKeyCommand
import com.cliuwu.app.ui.components.EmptyHint
import com.cliuwu.app.ui.components.focusRing
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Ivory
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Tungsten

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

    val appContext = LocalContext.current.applicationContext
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
    val activity = findActivity(LocalView.current.context)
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
        viewModel.onBack()
        onBack()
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
                onClick = {},
                modifier = Modifier.focusRing(CircleShape),
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = Ivory)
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
            var draggingFraction by remember { mutableStateOf<Float?>(null) }
            val duration = state.durationSeconds
            val reportedFraction = if (duration > 0.0) {
                (state.positionSeconds / duration).coerceIn(0.0, 1.0).toFloat()
            } else {
                0f
            }
            val sliderFraction = draggingFraction ?: reportedFraction
            val elapsedSeconds = draggingFraction?.let { (duration * it).toInt() }
                ?: state.positionSeconds.toInt()
            val remainingSeconds = (duration.toInt() - elapsedSeconds).coerceAtLeast(0)
            val focusManager = LocalFocusManager.current

            Slider(
                value = sliderFraction,
                onValueChange = { draggingFraction = it },
                onValueChangeFinished = {
                    draggingFraction?.let(viewModel::seekToFraction)
                    draggingFraction = null
                },
                enabled = state.ready && !state.ended && duration > 0.0,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Tập tiếp theo", tint = Muted)
                }
                IconButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Âm lượng", tint = Muted)
                }
                Spacer(Modifier.weight(1f))
                TextButtonLabel(if (subtitleCount > 0) "CC $subtitleCount" else "CC")
                Spacer(Modifier.width(14.dp))
                TextButtonLabel("1.0×")
                IconButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt player", tint = Muted)
                }
                IconButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Toàn màn hình", tint = Muted)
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
                }
            }
        }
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

@Composable
private fun TextButtonLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Ivory,
    )
}
