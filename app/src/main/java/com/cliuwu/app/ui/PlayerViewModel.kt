package com.cliuwu.app.ui

import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cliuwu.app.data.local.AppPreferences
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.CatalogRepository
import com.cliuwu.app.data.repository.NextEpisodeSelector
import com.cliuwu.app.data.repository.PlaybackLibrary
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.SubtitleOption
import com.cliuwu.app.data.repository.SubtitlesResult
import com.cliuwu.app.player.EngineState
import com.cliuwu.app.player.MpvConfig
import com.cliuwu.app.player.PlaybackResume
import com.cliuwu.app.player.PlayerEngine
import com.cliuwu.app.player.SubtitleCommand
import com.cliuwu.app.player.SubtitleStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val selection: PlaybackSelection,
    private val fetchSubtitlesFor: suspend (PlaybackSelection) -> SubtitlesResult,
    private val subtitleLanguage: Flow<String>,
    private val resumeStore: ResumePositionStore,
    private val engine: PlayerEngine,
    private val library: PlaybackLibrary = PlaybackLibrary.NoOp,
    private val autoPlayNext: Flow<Boolean> = flowOf(true),
    private val subtitleStyle: Flow<SubtitleStyle> = flowOf(SubtitleStyle()),
    private val defaultPlaybackSpeed: Flow<Double> = flowOf(1.0),
    private val hardwareDecoding: Flow<Boolean> = flowOf(true),
    private val resolveNextSelection: suspend (PlaybackSelection) -> PlaybackSelection? = { null },
) : ViewModel() {
    val engineState: StateFlow<EngineState> = engine.state
    val positionSeconds: StateFlow<Double> = engine.positionSeconds

    private val _activeSelection = MutableStateFlow(selection)
    val activeSelection: StateFlow<PlaybackSelection> = _activeSelection.asStateFlow()

    private val _subtitleCount = MutableStateFlow(0)
    val subtitleCount: StateFlow<Int> = _subtitleCount.asStateFlow()

    private val _subtitleErrorCount = MutableStateFlow(0)
    val subtitleErrorCount: StateFlow<Int> = _subtitleErrorCount.asStateFlow()

    private val _subtitlesLoading = MutableStateFlow(true)
    val subtitlesLoading: StateFlow<Boolean> = _subtitlesLoading.asStateFlow()

    private val _nextEpisodeLoading = MutableStateFlow(false)
    val nextEpisodeLoading: StateFlow<Boolean> = _nextEpisodeLoading.asStateFlow()

    private val _nextEpisodeError = MutableStateFlow<String?>(null)
    val nextEpisodeError: StateFlow<String?> = _nextEpisodeError.asStateFlow()

    private var resumePositionMs = 0L
    private var preferredLanguage = "vie"
    private var currentSubtitleStyle = SubtitleStyle()
    private var defaultSpeed = 1.0
    private var useHardwareDecoding = true
    private var subtitleCommands: List<SubtitleCommand> = emptyList()
    private var subtitleGeneration = 0
    private var released = false
    private var subtitleJob: Job? = null
    private var retryJob: Job? = null
    private var autoplayJob: Job? = null
    private var prefetchJob: Job? = null
    private var prefetchedNext: PrefetchedNext? = null
    private val prefetchedSubtitles = mutableMapOf<String, Deferred<SubtitlesResult?>>()
    private var recordedCompletedFor: String? = null
    private var selectionGeneration = 0
    private val progressWrites = ProgressWriteCoalescer(everyTicks = 3)

    private sealed interface NextResolution {
        data class Found(val selection: PlaybackSelection) : NextResolution
        data object NotFound : NextResolution
        data object Failed : NextResolution
    }

    private class PrefetchedNext(val sourceVideoId: String) {
        var job: Job? = null
        var resolution: NextResolution? = null
    }

    val canRetry: Boolean
        get() = engine.canRetry

    init {
        viewModelScope.launch {
            preferredLanguage = subtitleLanguage.firstOrDefault("vie")
            currentSubtitleStyle = subtitleStyle.firstOrDefault(SubtitleStyle())
            defaultSpeed = defaultPlaybackSpeed.firstOrDefault(1.0)
            useHardwareDecoding = hardwareDecoding.firstOrDefault(true)
            loadSelection(selection)
        }

        viewModelScope.launch {
            while (isActive) {
                delay(RESUME_SAVE_INTERVAL_MS)
                savePosition(forceLibrary = false)
            }
        }

        viewModelScope.launch {
            engineState.map { it.ended }.distinctUntilChanged().collect { ended ->
                if (ended) handleEnded()
            }
        }

        viewModelScope.launch {
            engineState.map { it.ready }.distinctUntilChanged().collect { ready ->
                if (ready && engineState.value.errorMessage == null) {
                    val current = _activeSelection.value
                    library.recordStarted(current, toDurationMs(engineState.value.durationSeconds))
                }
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

    fun play() {
        val state = engineState.value
        if (!state.ready) return
        if (state.ended) {
            replay()
        } else if (state.paused) {
            engine.setPaused(false)
        }
    }

    fun pause() {
        val state = engineState.value
        if (!state.ready || state.ended || state.paused) return
        engine.setPaused(true)
    }

    fun seekBy(deltaSeconds: Double) {
        val state = engineState.value
        if (!state.ready || state.ended) return
        val target = (engine.positionSeconds.value + deltaSeconds).coerceAtLeast(0.0)
        val clamped = if (state.durationSeconds > 0.0) {
            target.coerceAtMost(state.durationSeconds)
        } else {
            target
        }
        engine.seekTo(clamped)
        savePosition(positionOverrideSeconds = clamped)
    }

    fun seekToFraction(fraction: Float) {
        val state = engineState.value
        if (!state.ready || state.ended || state.durationSeconds <= 0.0) return
        val target = state.durationSeconds * fraction.coerceIn(0f, 1f)
        engine.seekTo(target)
        savePosition(positionOverrideSeconds = target)
    }

    fun selectSubtitleTrack(id: Int?) = engine.selectSubtitleTrack(id)

    fun selectAudioTrack(id: Int) = engine.selectAudioTrack(id)

    fun setSpeed(speed: Double) = engine.setSpeed(speed)

    fun playNextEpisode() {
        if (released || autoplayJob?.isActive == true || _nextEpisodeLoading.value) return
        val current = _activeSelection.value
        if (current.nextEpisodes.isEmpty()) return
        savePosition()
        retryJob?.cancel()
        retryJob = null
        val generation = selectionGeneration
        _nextEpisodeError.value = null
        _nextEpisodeLoading.value = true
        autoplayJob = viewModelScope.launch {
            try {
                val next = when (val resolution = resolveNextFor(current)) {
                    is NextResolution.Found -> resolution.selection
                    NextResolution.Failed -> {
                        _nextEpisodeError.value = "Không chuyển được tập tiếp theo"
                        return@launch
                    }
                    NextResolution.NotFound -> {
                        _nextEpisodeError.value = "Không tìm thấy nguồn phát cho tập tiếp theo"
                        return@launch
                    }
                }
                if (
                    released ||
                    generation != selectionGeneration ||
                    _activeSelection.value.videoId != current.videoId
                ) {
                    return@launch
                }
                savePosition()
                loadSelection(next)
            } finally {
                _nextEpisodeLoading.value = false
            }
        }
    }

    fun retry() {
        if (released || !canRetry || retryJob?.isActive == true) return
        autoplayJob?.cancel()
        autoplayJob = null
        selectionGeneration++
        retryJob = viewModelScope.launch {
            resumePositionMs = currentResumeMs()
            loadEngine(engineState.value.speed.coerceIn(0.25, 3.0))
            if (subtitleCommands.isEmpty()) {
                startSubtitleFetch(preferredLanguage, replace = true)
            }
        }
    }

    fun onBack() {
        persistAndRelease()
    }

    override fun onCleared() {
        persistAndRelease()
        super.onCleared()
    }

    private suspend fun loadSelection(target: PlaybackSelection) {
        val generation = selectionGeneration
        val savedResume = try {
            resumeStore.load(resumeKey(target))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            0L
        }
        if (released || generation != selectionGeneration) return
        selectionGeneration++
        _activeSelection.value = target
        resumePositionMs = savedResume
        subtitleCommands = emptyList()
        recordedCompletedFor = null
        _nextEpisodeError.value = null
        _subtitleCount.value = 0
        _subtitleErrorCount.value = 0
        loadEngine()
        startSubtitleFetch(preferredLanguage, replace = true)
        startNextPrefetch(target)
    }

    private fun replay() {
        autoplayJob?.cancel()
        autoplayJob = null
        selectionGeneration++
        resumePositionMs = 0L
        recordedCompletedFor = null
        loadEngine(engineState.value.speed.coerceIn(0.25, 3.0))
    }

    private fun resumeKey(target: PlaybackSelection = _activeSelection.value): String =
        PlaybackResume.positionKey(target.videoId)

    private fun loadEngine(speed: Double = defaultSpeed) {
        progressWrites.reset()
        val current = _activeSelection.value
        val options = MpvConfig.options(
            current.stream.stream.requestHeaders(),
            resumePositionMs,
            subtitleStyle = currentSubtitleStyle,
            playbackSpeed = speed,
            hardwareDecoding = useHardwareDecoding,
        )
        engine.load(
            current.stream.stream.url.orEmpty(),
            options,
            MpvConfig.slangOption(preferredLanguage),
        )
        engine.setSubtitles(subtitleCommands)
    }

    private fun currentResumeMs(): Long {
        val state = engineState.value
        if (state.ended) return 0L
        val positionMs = toDurationMs(engine.positionSeconds.value)
        val durationMs = toDurationMs(state.durationSeconds)
        return if (PlaybackResume.shouldSave(positionMs, durationMs)) {
            positionMs
        } else {
            resumePositionMs
        }
    }

    private fun handleEnded() {
        val state = engineState.value
        val finished = _activeSelection.value
        val durationMs = toDurationMs(state.durationSeconds)
        resumePositionMs = 0L
        resumeStore.clearAsync(resumeKey(finished))
        recordCompletedIfNeeded(finished, durationMs)
        if (finished.nextEpisodes.isEmpty() || released) return
        // A manual next already resolving owns the transition; do not cancel it.
        if (_nextEpisodeLoading.value) return

        autoplayJob?.cancel()
        val generation = selectionGeneration
        autoplayJob = viewModelScope.launch {
            val enabled = try {
                autoPlayNext.first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                true
            }
            if (!enabled) return@launch
            val resolution = resolveNextFor(finished)
            if (resolution !is NextResolution.Found) return@launch
            val next = resolution.selection
            if (
                released ||
                generation != selectionGeneration ||
                _activeSelection.value.videoId != finished.videoId
            ) {
                return@launch
            }
            loadSelection(next)
        }
    }

    private fun recordCompletedIfNeeded(target: PlaybackSelection, durationMs: Long) {
        if (recordedCompletedFor == target.videoId) return
        recordedCompletedFor = target.videoId
        library.recordCompleted(target, durationMs)
    }

    private fun startNextPrefetch(current: PlaybackSelection) {
        prefetchJob?.cancel()
        prefetchJob = null
        prefetchedNext = null
        if (released || current.nextEpisodes.isEmpty()) return

        val holder = PrefetchedNext(current.videoId)
        prefetchedNext = holder
        val job = viewModelScope.launch {
            val resolution = resolveNextResult(current)
            if (
                released ||
                prefetchedNext !== holder ||
                _activeSelection.value.videoId != current.videoId
            ) {
                return@launch
            }
            holder.resolution = resolution
            if (resolution is NextResolution.Found) {
                prefetchSubtitles(resolution.selection)
            }
        }
        holder.job = job
        prefetchJob = job
    }

    private fun prefetchSubtitles(target: PlaybackSelection) {
        prefetchedSubtitles.remove(target.videoId)?.cancel()
        while (prefetchedSubtitles.size >= 2) {
            val oldestKey = prefetchedSubtitles.keys.first()
            prefetchedSubtitles.remove(oldestKey)?.cancel()
        }
        prefetchedSubtitles[target.videoId] = viewModelScope.async {
            try {
                fetchSubtitlesFor(target)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun resolveNextFor(current: PlaybackSelection): NextResolution {
        val holder = prefetchedNext?.takeIf { it.sourceVideoId == current.videoId }
        if (holder != null) {
            holder.job?.join()
            val resolution = holder.resolution
            if (resolution is NextResolution.Found) return resolution
        }
        return resolveNextResult(current)
    }

    private suspend fun resolveNextResult(current: PlaybackSelection): NextResolution =
        try {
            resolveNextSelection(current)?.let(NextResolution::Found) ?: NextResolution.NotFound
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            NextResolution.Failed
        }

    private fun startSubtitleFetch(language: String, replace: Boolean = false) {
        if (!replace && subtitleJob?.isActive == true) return
        subtitleJob?.cancel()
        val generation = ++subtitleGeneration
        _subtitlesLoading.value = true
        subtitleJob = viewModelScope.launch {
            try {
                fetchSubtitles(language)
            } finally {
                if (generation == subtitleGeneration) {
                    _subtitlesLoading.value = false
                }
            }
        }
    }

    private suspend fun fetchSubtitles(language: String) {
        val target = _activeSelection.value
        try {
            val prefetched = prefetchedSubtitles[target.videoId]
            val result = if (prefetched != null) {
                val value = prefetched.await()
                prefetchedSubtitles.remove(target.videoId, prefetched)
                value ?: fetchSubtitlesFor(target)
            } else {
                fetchSubtitlesFor(target)
            }
            if (_activeSelection.value.videoId != target.videoId) return
            _subtitleCount.value = result.subtitles.size
            _subtitleErrorCount.value = result.errors.size
            subtitleCommands = MpvConfig.subtitleCommands(result.subtitles, language)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            if (_activeSelection.value.videoId != target.videoId) return
            _subtitleErrorCount.value = 1
            subtitleCommands = MpvConfig.subtitleCommands(target.subtitles, language)
            _subtitleCount.value = target.subtitles.size
        }
        engine.setSubtitles(subtitleCommands)
    }

    private fun savePosition(
        forceLibrary: Boolean = true,
        positionOverrideSeconds: Double? = null,
    ) {
        if (released) return
        val state = engineState.value
        val current = _activeSelection.value
        if (state.ended) {
            resumePositionMs = 0L
            resumeStore.clearAsync(resumeKey(current))
            recordCompletedIfNeeded(current, toDurationMs(state.durationSeconds))
            return
        }
        if (!state.ready || state.errorMessage != null) return

        val positionMs = toDurationMs(positionOverrideSeconds ?: engine.positionSeconds.value)
        val durationMs = toDurationMs(state.durationSeconds)
        if (positionOverrideSeconds != null && PlaybackResume.isBelowResumeThreshold(positionMs)) {
            recordedCompletedFor = null
            resumePositionMs = 0L
            resumeStore.clearAsync(resumeKey(current))
            library.clearProgress(current)
            return
        }
        when {
            PlaybackResume.shouldSave(positionMs, durationMs) -> {
                recordedCompletedFor = null
                resumePositionMs = positionMs
                resumeStore.saveAsync(resumeKey(current), positionMs)
                if (progressWrites.shouldWrite(forceLibrary)) {
                    library.recordProgress(current, positionMs, durationMs)
                }
            }
            PlaybackResume.shouldClear(positionMs, durationMs) -> {
                resumePositionMs = 0L
                resumeStore.clearAsync(resumeKey(current))
                recordCompletedIfNeeded(current, durationMs)
            }
        }
    }

    private fun persistAndRelease() {
        if (released) return
        savePosition()
        released = true
        subtitleJob?.cancel()
        retryJob?.cancel()
        autoplayJob?.cancel()
        prefetchJob?.cancel()
        prefetchedNext?.job?.cancel()
        prefetchedNext = null
        prefetchedSubtitles.values.forEach { it.cancel() }
        prefetchedSubtitles.clear()
        engine.release()
    }

    private suspend fun <T> Flow<T>.firstOrDefault(default: T): T = try {
        first()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        default
    }

    private fun toDurationMs(seconds: Double): Long =
        (seconds.coerceAtLeast(0.0) * 1000.0).toLong()

    companion object {
        private const val RESUME_SAVE_INTERVAL_MS = 5_000L

        fun factory(
            selection: PlaybackSelection,
            catalog: CatalogRepository,
            preferences: AppPreferences,
            resumeStore: ResumePositionStore,
            library: PlaybackLibrary = PlaybackLibrary.NoOp,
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
                        library = library,
                        autoPlayNext = preferences.autoPlayNext,
                        subtitleStyle = preferences.subtitleStyle,
                        defaultPlaybackSpeed = preferences.defaultPlaybackSpeed,
                        hardwareDecoding = preferences.hardwareDecoding,
                        resolveNextSelection = resolve@{ current ->
                            val remaining = current.nextEpisodes
                            for ((index, next) in remaining.withIndex()) {
                                val streams = try {
                                    catalog.fetchStreams(current.mediaType, next.videoId)
                                } catch (cancellation: CancellationException) {
                                    throw cancellation
                                } catch (_: Exception) {
                                    continue
                                }
                                val option = NextEpisodeSelector.select(
                                    streams.streams,
                                    current.stream.stream.behaviorHints.bingeGroup,
                                ) ?: continue
                                return@resolve current.copy(
                                    episodeLabel = next.label,
                                    videoId = next.videoId,
                                    stream = option,
                                    subtitles = option.stream.subtitles.map { subtitle ->
                                        SubtitleOption(option.addonName, subtitle)
                                    },
                                    nextEpisodes = remaining.drop(index + 1),
                                )
                            }
                            null
                        },
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
