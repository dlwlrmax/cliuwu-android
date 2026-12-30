package com.cliuwu.app.player

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow

data class EngineState(
    val ready: Boolean = false,
    val paused: Boolean = true,
    val durationSeconds: Double = 0.0,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val errorMessage: String? = null,
    val audioTracks: List<PlayerTrack> = emptyList(),
    val subtitleTracks: List<PlayerTrack> = emptyList(),
    val selectedAudioId: Int? = null,
    val selectedSubtitleId: Int? = null,
    val speed: Double = 1.0,
)

interface PlayerEngine {
    val state: StateFlow<EngineState>
    val positionSeconds: StateFlow<Double>
    val canRetry: Boolean get() = true

    fun load(url: String, options: MpvOptions, slang: String?)
    fun setSubtitles(commands: List<SubtitleCommand>)
    fun attachSurface(surface: Surface)
    fun setSurfaceSize(width: Int, height: Int)
    fun detachSurface()
    fun setPaused(paused: Boolean)
    fun seekTo(seconds: Double)
    fun selectSubtitleTrack(id: Int?)
    fun selectAudioTrack(id: Int)
    fun setSpeed(speed: Double)
    fun release()
}
