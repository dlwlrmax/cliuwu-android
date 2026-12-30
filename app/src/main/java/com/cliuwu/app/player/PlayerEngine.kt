package com.cliuwu.app.player

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow

data class EngineState(
    val ready: Boolean = false,
    val paused: Boolean = true,
    val positionSeconds: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val errorMessage: String? = null,
)

interface PlayerEngine {
    val state: StateFlow<EngineState>
    val canRetry: Boolean get() = true

    fun load(url: String, options: MpvOptions, slang: String?)
    fun setSubtitles(commands: List<SubtitleCommand>)
    fun attachSurface(surface: Surface)
    fun setSurfaceSize(width: Int, height: Int)
    fun detachSurface()
    fun setPaused(paused: Boolean)
    fun seekTo(seconds: Double)
    fun release()
}
