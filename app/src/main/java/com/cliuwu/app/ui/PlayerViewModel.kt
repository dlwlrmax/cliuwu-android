package com.cliuwu.app.ui

import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.SubtitlesResult
import com.cliuwu.app.player.EngineState
import com.cliuwu.app.player.MpvConfig
import com.cliuwu.app.player.PlaybackResume
import com.cliuwu.app.player.PlayerEngine
import com.cliuwu.app.player.SubtitleCommand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val selection: PlaybackSelection,
    private val fetchSubtitlesFor: suspend (PlaybackSelection) -> SubtitlesResult,
    private val subtitleLanguage: Flow<String>,
    private val resumeStore: ResumePositionStore,
    private val engine: PlayerEngine,
) : ViewModel() {
    val engineState: StateFlow<EngineState> = engine.state

    private val _subtitleCount = MutableStateFlow(0)
    val subtitleCount: StateFlow<Int> = _subtitleCount.asStateFlow()

    private val _subtitleErrorCount = MutableStateFlow(0)
    val subtitleErrorCount: StateFlow<Int> = _subtitleErrorCount.asStateFlow()

    private val _subtitlesLoading = MutableStateFlow(true)
    val subtitlesLoading: StateFlow<Boolean> = _subtitlesLoading.asStateFlow()

    private val resumeKey = PlaybackResume.positionKey(selection.videoId)
    private val streamUrl = selection.stream.stream.url.orEmpty()
    private val requestHeaders = selection.stream.stream.requestHeaders()

    private var resumePositionMs = 0L
    private var preferredLanguage = "vie"
    private var subtitleCommands: List<SubtitleCommand> = emptyList()
    private var released = false
    private var subtitleJob: Job? = null
    private var retryJob: Job? = null

    val canRetry: Boolean
        get() = engine.canRetry

    init {
        viewModelScope.launch {
            resumePositionMs = runCatching { resumeStore.load(resumeKey) }.getOrNull() ?: 0L
            preferredLanguage = runCatching { subtitleLanguage.first() }.getOrDefault("vie")
            loadEngine()
            startSubtitleFetch(preferredLanguage)
        }

        viewModelScope.launch {
            while (isActive) {
                delay(RESUME_SAVE_INTERVAL_MS)
                savePosition()
            }
        }

        viewModelScope.launch {
            engineState.map { it.ended }.distinctUntilChanged().collect { ended ->
                if (ended) resumeStore.clearAsync(resumeKey)
            }
        }

        viewModelScope.launch {
            engineState.map { it.paused }.distinctUntilChanged().collect { paused ->
                if (paused) savePosition()
            }
        }
    }

    fun attachSurface(surface: Surface) = engine.attachSurface(surface)

    fun setSurfaceSize(width: Int, height: Int) = engine.setSurfaceSize(width, height)

    fun detachSurface() = engine.detachSurface()

    fun togglePlay() {
        val state = engineState.value
        if (!state.ready) return
        if (state.ended) {
            replay()
        } else {
            engine.setPaused(!state.paused)
        }
    }

    fun seekBy(deltaSeconds: Double) {
        val state = engineState.value
        if (!state.ready || state.ended) return
        val target = (state.positionSeconds + deltaSeconds).coerceAtLeast(0.0)
        engine.seekTo(if (state.durationSeconds > 0.0) target.coerceAtMost(state.durationSeconds) else target)
    }

    fun seekToFraction(fraction: Float) {
        val state = engineState.value
        if (!state.ready || state.ended || state.durationSeconds <= 0.0) return
        engine.seekTo(state.durationSeconds * fraction.coerceIn(0f, 1f))
    }

    fun retry() {
        if (released || !canRetry || retryJob?.isActive == true) return
        retryJob = viewModelScope.launch {
            resumePositionMs = currentResumeMs()
            loadEngine()
            if (subtitleCommands.isEmpty()) startSubtitleFetch(preferredLanguage)
        }
    }

    fun onBack() {
        persistAndRelease()
    }

    override fun onCleared() {
        persistAndRelease()
        super.onCleared()
    }

    private fun replay() {
        resumePositionMs = 0L
        loadEngine()
    }

    private fun loadEngine() {
        val options = MpvConfig.options(requestHeaders, resumePositionMs)
        engine.load(streamUrl, options, MpvConfig.slangOption(preferredLanguage))
    }

    private fun currentResumeMs(): Long {
        val state = engineState.value
        if (state.ended) return 0L
        val positionMs = (state.positionSeconds * 1000.0).toLong()
        val durationMs = (state.durationSeconds * 1000.0).toLong()
        return if (PlaybackResume.shouldSave(positionMs, durationMs)) {
            positionMs
        } else {
            resumePositionMs
        }
    }

    private fun startSubtitleFetch(language: String) {
        if (subtitleJob?.isActive == true) return
        subtitleJob = viewModelScope.launch { fetchSubtitles(language) }
    }

    private suspend fun fetchSubtitles(language: String) {
        _subtitlesLoading.value = true
        try {
            val result = fetchSubtitlesFor(selection)
            _subtitleCount.value = result.subtitles.size
            _subtitleErrorCount.value = result.errors.size
            subtitleCommands = MpvConfig.subtitleCommands(result.subtitles, language)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            _subtitleErrorCount.value = 1
            subtitleCommands = MpvConfig.subtitleCommands(selection.subtitles, language)
            _subtitleCount.value = selection.subtitles.size
        } finally {
            _subtitlesLoading.value = false
        }
        engine.setSubtitles(subtitleCommands)
    }

    private fun savePosition() {
        if (released) return
        val state = engineState.value
        if (state.ended) {
            resumePositionMs = 0L
            resumeStore.clearAsync(resumeKey)
            return
        }
        if (!state.ready || state.errorMessage != null) return

        val positionMs = (state.positionSeconds * 1000.0).toLong()
        val durationMs = (state.durationSeconds * 1000.0).toLong()
        when {
            PlaybackResume.shouldSave(positionMs, durationMs) -> {
                resumePositionMs = positionMs
                resumeStore.saveAsync(resumeKey, positionMs)
            }
            PlaybackResume.shouldClear(positionMs, durationMs) -> {
                resumePositionMs = 0L
                resumeStore.clearAsync(resumeKey)
            }
        }
    }

    private fun persistAndRelease() {
        if (released) return
        savePosition()
        released = true
        subtitleJob?.cancel()
        retryJob?.cancel()
        engine.release()
    }

    companion object {
        private const val RESUME_SAVE_INTERVAL_MS = 5_000L

        fun factory(
            selection: PlaybackSelection,
            catalog: CatalogRepository,
            preferences: AppPreferences,
            resumeStore: ResumePositionStore,
            engineFactory: () -> PlayerEngine,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
                    return PlayerViewModel(
                        selection = selection,
                        fetchSubtitlesFor = { selected ->
                            catalog.fetchSubtitles(selected.mediaType, selected.videoId, selected.stream)
                        },
                        subtitleLanguage = preferences.subtitleLanguage,
                        resumeStore = resumeStore,
                        engine = engineFactory(),
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
