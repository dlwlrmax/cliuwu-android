package com.cliuwu.app.player

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.propFlow
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MpvPlayerEngine(context: Context) : PlayerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(EngineState())
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private val _positionSeconds = MutableStateFlow(0.0)
    override val positionSeconds: StateFlow<Double> = _positionSeconds.asStateFlow()
    private val appFilesDir = context.applicationContext.filesDir
    private val caFile = File(MpvConfig.tlsCaFile(appFilesDir))
    private val itimFile = File(MpvConfig.bundledFontsDir(appFilesDir), "Itim-Regular.ttf")

    private val mpv: MPV? = try {
        val appContext = context.applicationContext
        // libmpv does not use Android's CA store and the library does not
        // extract its packaged cacert.pem before creating MPV.
        val copied = MpvConfig.ensureCaBundle(
            openAsset = { appContext.assets.open("cacert.pem") },
            targetFile = caFile,
        )
        if (!copied) error("CA bundle unavailable")
        val fontCopied = MpvConfig.ensureBundledFont(
            openAsset = { appContext.assets.open("fonts/Itim-Regular.ttf") },
            targetFile = itimFile,
        )
        if (!fontCopied) Log.w(TAG, "Bundled subtitle font unavailable")
        val player = MPV(appContext)
        try {
            if (player.setOptionString("tls-ca-file", caFile.absolutePath) < 0) {
                error("tls-ca-file rejected")
            }
            player.setOptionString("hwdec", "auto")
            player.setOptionString("sub-auto", "no")
            player.setOptionString("force-window", "no")
            val customizationFailures = MpvCustomization.loadInto(player, appFilesDir)
            if (customizationFailures.isNotEmpty()) {
                Log.w(
                    TAG,
                    "mpv custom config commands failed: ${customizationFailures.joinToString()}",
                )
            }
            // Keep app-critical options after user config so bad config cannot
            // disable TLS verification or create a window before the Surface exists.
            for ((name, value) in MpvConfig.forcedOptions(caFile.absolutePath)) {
                if (player.setOptionString(name, value) < 0) {
                    error("mpv option rejected: $name")
                }
            }
            if (fontCopied) {
                val fontsDir = MpvConfig.bundledFontsDir(appFilesDir).absolutePath
                if (player.setOptionString("sub-fonts-dir", fontsDir) < 0) {
                    Log.w(TAG, "Failed to apply playback option sub-fonts-dir")
                }
            }
            player
        } catch (failure: Throwable) {
            closeAsync(player)
            throw failure
        }
    } catch (_: Throwable) {
        _state.update {
            it.copy(
                ready = false,
                buffering = false,
                errorMessage = "Trình phát libmpv không khả dụng trên thiết bị này",
            )
        }
        null
    }

    override val canRetry: Boolean
        get() = mpv != null

    private var surfaceAttached = false
    private var released = false
    private var pendingLoad: LoadRequest? = null
    private var pendingSubtitles: List<SubtitleCommand> = emptyList()
    private var subtitlesApplied = false
    private var manualSubtitleSelection = false
    private val timePosGate = TimePosGate()

    private data class LoadRequest(
        val url: String,
        val options: MpvOptions,
        val slang: String?,
    )

    internal fun getPropertyForTest(property: String): Any? = when (property) {
        "tls-verify" -> mpv?.getPropertyBoolean(property)
        "force-window" -> mpv?.getPropertyString(property)
        else -> null
    }

    init {
        mpv?.let { player ->
            scope.launch {
                player.propFlow<Double>("time-pos", 0.0).collect { value ->
                    if (!value.isFinite()) return@collect
                    val position = value.coerceAtLeast(0.0)
                    if (timePosGate.shouldEmit(position, SystemClock.elapsedRealtime())) {
                        _positionSeconds.value = position
                    }
                }
            }
            scope.launch {
                player.propFlow<Double>("duration", 0.0).collect { value ->
                    val duration = value.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    _state.update { it.copy(durationSeconds = duration) }
                }
            }
            scope.launch {
                player.propFlow<Boolean>("pause", true).collect { paused ->
                    _state.update { it.copy(paused = paused) }
                }
            }
            scope.launch {
                player.propFlow<Boolean>("paused-for-cache", false).collect { buffering ->
                    _state.update { it.copy(buffering = buffering) }
                }
            }
            scope.launch {
                player.propFlow<MPVNode>("track-list", MPVNode.None).collect { node ->
                    val tracks = PlayerTrackParser.parse(node)
                    _state.update {
                        it.copy(
                            audioTracks = tracks.audioTracks,
                            subtitleTracks = tracks.subtitleTracks,
                            selectedAudioId = tracks.selectedAudioId,
                            selectedSubtitleId = tracks.selectedSubtitleId,
                        )
                    }
                }
            }
            scope.launch {
                player.propFlow<Double>("speed", 1.0).collect { value ->
                    val speed = value.takeIf { it.isFinite() }?.coerceIn(0.25, 3.0) ?: 1.0
                    _state.update { it.copy(speed = speed) }
                }
            }
            scope.launch {
                player.eventFlow.collect { (eventId, data) -> handleEvent(eventId, data) }
            }
        }
    }

    override fun load(url: String, options: MpvOptions, slang: String?) {
        if (mpv == null || released) return

        if (!MpvConfig.isSupportedUrl(url)) {
            pendingLoad = null
            _state.update {
                it.copy(
                    ready = false,
                    buffering = false,
                    errorMessage = "Chỉ hỗ trợ luồng HTTP(S)",
                )
            }
            return
        }

        pendingLoad = LoadRequest(url.trim(), options, slang)
        pendingSubtitles = emptyList()
        subtitlesApplied = false
        manualSubtitleSelection = false
        val start = options.startSeconds ?: 0.0
        timePosGate.reset(start)
        _positionSeconds.value = start
        _state.update {
            it.copy(
                ready = false,
                paused = true,
                durationSeconds = 0.0,
                buffering = true,
                ended = false,
                errorMessage = null,
                audioTracks = emptyList(),
                subtitleTracks = emptyList(),
                selectedAudioId = null,
                selectedSubtitleId = null,
            )
        }
        if (surfaceAttached) startPendingLoad()
    }

    private fun startPendingLoad() {
        val request = pendingLoad ?: return
        val player = mpv ?: return
        pendingLoad = null

        request.options.startSeconds?.let {
            player.setOptionString(
                "start",
                MpvConfig.secondsOptionValue((it * 1000.0).roundToLong()),
            )
        } ?: player.setOptionString("start", "none")
        request.slang?.let { player.setOptionString("slang", it) }
        if (!request.options.hardwareDecoding) {
            if (player.setOptionString("hwdec", "no") < 0) {
                Log.w(TAG, "Failed to apply playback option hwdec")
            }
        }
        for ((name, value) in MpvConfig.styleOptions(request.options.subtitleStyle, request.options.playbackSpeed)) {
            if (player.setOptionString(name, value) < 0) {
                Log.w(TAG, "Failed to apply playback option $name")
            }
        }

        // Headers and user-agent are file-local so subtitle/addon requests made
        // by this mpv instance never receive stream credentials.
        val fileOptions = MpvConfig.loadfileOptions(request.options)
        val result = if (fileOptions != null) {
            player.command("loadfile", request.url, "replace", "-1", fileOptions)
        } else {
            player.command("loadfile", request.url, "replace")
        }
        if (result < 0) {
            _state.update {
                it.copy(
                    ready = false,
                    buffering = false,
                    errorMessage = "Không thể phát video: ${player.errorString(result)}",
                )
            }
            return
        }
        player.setPropertyBoolean("pause", false)
    }

    override fun setSubtitles(commands: List<SubtitleCommand>) {
        if (released) return
        pendingSubtitles = commands
        applySubtitlesIfReady()
    }

    override fun attachSurface(surface: Surface) {
        val player = mpv ?: return
        if (released) return
        if (surfaceAttached) {
            player.detachSurface()
        }
        player.attachSurface(surface)
        player.setOptionString("force-window", "yes")
        player.setPropertyString("vo", "gpu")
        surfaceAttached = true
        startPendingLoad()
    }

    override fun setSurfaceSize(width: Int, height: Int) {
        if (released || width <= 0 || height <= 0) return
        mpv?.setPropertyString("android-surface-size", "${width}x${height}")
    }

    override fun detachSurface() {
        if (released) return
        val player = mpv ?: return
        if (!surfaceAttached) return
        player.setPropertyString("vo", "null")
        player.setOptionString("force-window", "no")
        player.detachSurface()
        surfaceAttached = false
    }

    override fun setPaused(paused: Boolean) {
        if (released) return
        mpv?.setPropertyBoolean("pause", paused)
    }

    override fun seekTo(seconds: Double) {
        if (released) return
        val player = mpv ?: return
        val target = seconds.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: return
        player.command("seek", MpvConfig.secondsOptionValue((target * 1000.0).roundToLong()), "absolute")
        timePosGate.reset(target)
        _positionSeconds.value = target
    }

    override fun selectSubtitleTrack(id: Int?) {
        if (released) return
        val player = mpv ?: return
        if (id != null && id <= 0) return
        manualSubtitleSelection = true
        player.setPropertyString("sid", id?.toString() ?: "no")
        _state.update { it.copy(selectedSubtitleId = id) }
    }

    override fun selectAudioTrack(id: Int) {
        if (released || id <= 0) return
        val player = mpv ?: return
        player.setPropertyInt("aid", id)
        _state.update { it.copy(selectedAudioId = id) }
    }

    override fun setSpeed(speed: Double) {
        if (released) return
        val player = mpv ?: return
        val target = speed.takeIf { it.isFinite() }?.coerceIn(0.25, 3.0) ?: return
        player.setPropertyDouble("speed", target)
        _state.update { it.copy(speed = target) }
    }

    override fun release() {
        if (released) return
        pendingLoad = null
        pendingSubtitles = emptyList()
        val player = mpv
        if (player != null) {
            // Stop decoding/audio synchronously before detaching and closing off-thread.
            player.setPropertyBoolean("pause", true)
            player.command("stop")
        }
        detachSurface()
        released = true
        scope.cancel()
        // nativeDestroy can block for seconds while libmpv joins playback threads;
        // never do it on the main thread (it caused an input-dispatch ANR on Back).
        if (player != null) {
            closeAsync(player)
        }
    }

    private companion object {
        const val TAG = "MpvPlayerEngine"

        // One daemon thread serializes native teardown without creating per-session scopes.
        val closeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
            Thread(task, "mpv-close").apply { isDaemon = true }
        }

        fun closeAsync(player: MPV) {
            closeExecutor.execute {
                runCatching { player.close() }.onFailure {
                    Log.w(TAG, "Failed to close libmpv", it)
                }
            }
        }
    }

    private fun handleEvent(eventId: Int, data: MPVNode) {
        if (released) return
        when (eventId) {
            MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> {
                _state.update {
                    it.copy(ready = true, buffering = false, ended = false, errorMessage = null)
                }
                applySubtitlesIfReady()
            }
            MPV.mpvEvent.MPV_EVENT_END_FILE -> handleEndFile(data)
        }
    }

    private fun handleEndFile(data: MPVNode) {
        when (val outcome = MpvEventParser.endFile(
            reason = data["reason"]?.asString(),
            fileError = data["file_error"]?.asString(),
        )) {
            EndFileOutcome.Eof -> _state.update {
                it.copy(ended = true, buffering = false, paused = true)
            }
            is EndFileOutcome.Error -> {
                val message = outcome.message ?: "Không phát được video"
                _state.update {
                    it.copy(
                        ready = false,
                        buffering = false,
                        errorMessage = "Lỗi phát video: $message",
                    )
                }
            }
            EndFileOutcome.Other -> Unit
        }
    }

    private fun applySubtitlesIfReady() {
        if (subtitlesApplied || pendingSubtitles.isEmpty()) return
        val player = mpv ?: return
        if (!_state.value.ready || released) return
        val commands = if (manualSubtitleSelection) {
            MpvConfig.withoutSelectionFlags(pendingSubtitles)
        } else {
            pendingSubtitles
        }
        for (command in commands) {
            player.command(*command.toMpvArgs().toTypedArray())
        }
        if (manualSubtitleSelection) {
            player.setPropertyString("sid", _state.value.selectedSubtitleId?.toString() ?: "no")
        }
        subtitlesApplied = true
    }
}
