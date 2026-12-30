package com.cliuwu.app.ui

import android.view.Surface
import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.addon.ProxyHeaders
import com.cliuwu.app.data.addon.Stream
import com.cliuwu.app.data.addon.StreamBehaviorHints
import com.cliuwu.app.data.addon.Subtitle
import com.cliuwu.app.data.catalog.StreamOption
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.PlaybackEpisode
import com.cliuwu.app.data.repository.PlaybackLibrary
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.StreamOptionSupport
import com.cliuwu.app.data.repository.SubtitleOption
import com.cliuwu.app.data.repository.SubtitlesResult
import com.cliuwu.app.player.EngineState
import com.cliuwu.app.player.MpvOptions
import com.cliuwu.app.player.PlayerEngine
import com.cliuwu.app.player.SubtitleCommand
import com.cliuwu.app.player.SubtitleStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsAtSavedPositionWithMergedHeadersAndPreferredSubtitle() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 120_000L)
        val viewModel = createViewModel(
            engine = engine,
            store = store,
            subtitles = listOf(
                subtitleOption("https://sub/eng.srt", "eng", "English"),
                subtitleOption("https://sub/vi.srt", "vi-VN", "Tiếng Việt"),
            ),
        )

        assertEquals("https://stream.test/video.mkv", engine.loadedUrl)
        assertEquals("Bearer proxy", engine.loadedOptions?.httpHeaderFields?.removePrefix("Authorization: "))
        assertEquals(120.0, engine.loadedOptions?.startSeconds!!, 0.001)
        assertEquals("vie,vi", engine.loadedSlang)
        assertEquals(0, viewModel.subtitleErrorCount.value)
        assertEquals(2, viewModel.subtitleCount.value)
        assertEquals(false, viewModel.subtitlesLoading.value)

        val commands = engine.subtitleCommands.orEmpty()
        assertEquals(2, commands.size)
        assertEquals("auto", commands[0].flags)
        assertEquals("select", commands[1].flags)
        assertEquals("https://sub/vi.srt", commands[1].url)
    }

    @Test
    fun selectFirstSubtitleWhenPreferredLanguageMissing() {
        val engine = FakeEngine()
        val viewModel = createViewModel(
            engine = engine,
            subtitles = listOf(
                subtitleOption("https://sub/eng.srt", "eng", "English"),
                subtitleOption("https://sub/jpn.srt", "jpn", "日本語"),
            ),
        )

        assertEquals("select", engine.subtitleCommands?.first()?.flags)
        assertEquals("eng", engine.subtitleCommands?.first()?.lang)
        assertEquals(2, viewModel.subtitleCount.value)
    }

    @Test
    fun subtitleFetchFailureFallsBackToEmbeddedSubtitles() {
        val engine = FakeEngine()
        val embedded = listOf(subtitleOption("https://sub/embedded.srt", "vie", "Embedded"))
        val viewModel = createViewModel(
            engine = engine,
            subtitles = null,
            embeddedSubtitles = embedded,
        )

        assertEquals(1, viewModel.subtitleErrorCount.value)
        assertEquals(1, viewModel.subtitleCount.value)
        assertEquals("https://sub/embedded.srt", engine.subtitleCommands?.single()?.url)
        assertEquals("select", engine.subtitleCommands?.single()?.flags)
    }

    @Test
    fun controlsClampSeeksAndEndClearsResume() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 0L)
        val viewModel = createViewModel(engine = engine, store = store)

        engine.setPositionOnly(3.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 100.0,
        )

        viewModel.seekBy(-10.0)
        viewModel.seekBy(200.0)
        viewModel.seekToFraction(0.5f)
        assertEquals(listOf(0.0, 100.0, 50.0), engine.seeks)

        viewModel.togglePlay()
        assertEquals(listOf(true), engine.pauseCalls)

        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)
        assertTrue(store.cleared.any { it == "resume_ms:tt1:1:1" })
    }

    @Test
    fun backSavesPositionAndReleasesEngineOnce() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 0L)
        val viewModel = createViewModel(engine = engine, store = store)

        engine.setPositionOnly(30.5)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )

        viewModel.onBack()
        viewModel.onBack()

        assertEquals(1, engine.releaseCalls)
        assertEquals(listOf("resume_ms:tt1:1:1" to 30_500L), store.saved)
        assertTrue(store.cleared.isEmpty())
    }

    @Test
    fun nearEndPositionClearsResumeInsteadOfSaving() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 120_000L)
        val viewModel = createViewModel(engine = engine, store = store)

        engine.setPositionOnly(580.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )

        viewModel.onBack()

        assertTrue(store.saved.isEmpty())
        assertEquals(listOf("resume_ms:tt1:1:1"), store.cleared)
    }

    @Test
    fun retryAfterPlaybackErrorUsesCurrentPosition() {
        val engine = FakeEngine()
        val viewModel = createViewModel(engine = engine)

        engine.setPositionOnly(45.0)
        engine.stateValue = EngineState(
            ready = false,
            paused = true,
            durationSeconds = 600.0,
            errorMessage = "Lỗi phát video: stream failed",
        )
        viewModel.retry()

        assertEquals(2, engine.loadCalls)
        assertEquals(45.0, engine.loadedOptions?.startSeconds!!, 0.001)
    }

    @Test
    fun retryIsIgnoredWhenEngineIsUnavailable() {
        val engine = FakeEngine().apply { retryable = false }
        val viewModel = createViewModel(engine = engine)

        engine.stateValue = EngineState(
            ready = false,
            errorMessage = "Trình phát libmpv không khả dụng trên thiết bị này",
        )
        viewModel.retry()

        assertEquals(1, engine.loadCalls)
        assertTrue(!viewModel.canRetry)
    }

    @Test
    fun autoplaySwitchesToNextEpisodeWhenCurrentEnds() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        var resolverArg: PlaybackSelection? = null
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val viewModel = createViewModel(
            engine = engine,
            library = library,
            initialSelection = initial,
            resolveNext = { current ->
                resolverArg = current
                next
            },
        )

        engine.setPositionOnly(600.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)

        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals("https://next.test/video.mkv", engine.loadedUrl)
        assertEquals(2, engine.loadCalls)
        assertEquals("tt1:1:1", resolverArg?.videoId)
        assertTrue(library.completed.contains("tt1:1:1"))

        engine.setPositionOnly(0.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        assertTrue(library.started.contains("tt1:1:2"))
    }

    @Test
    fun autoplayDisabledKeepsEndedSelection() {
        val engine = FakeEngine()
        var resolverCalls = 0
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = {
                resolverCalls++
                StreamOptionSupport.selection(videoId = "tt1:1:2", label = "S01E02")
            },
        )

        engine.setPositionOnly(600.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)

        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)
        assertEquals(1, engine.loadCalls)
        // Prefetching does not enable autoplay or switch the selection.
        assertEquals(1, resolverCalls)
    }

    @Test
    fun playbackRecordsProgressAndCompletionInLibrary() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val viewModel = createViewModel(engine = engine, library = library)

        engine.setPositionOnly(30.5)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        assertTrue(library.started.contains("tt1:1:1"))

        engine.stateValue = engine.stateValue.copy(paused = true)
        assertTrue(library.progress.any { it.first == "tt1:1:1" && it.second == 30_500L })

        engine.stateValue = engine.stateValue.copy(paused = false)
        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)
        assertTrue(library.completed.contains("tt1:1:1"))
    }

    @Test
    fun replayCancelsInFlightAutoplay() {
        val engine = FakeEngine()
        val resolverResult = CompletableDeferred<PlaybackSelection?>()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            resolveNext = { resolverResult.await() },
        )
        engine.setPositionOnly(600.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = true,
            durationSeconds = 600.0,
            ended = true,
        )
        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)

        viewModel.togglePlay()
        resolverResult.complete(
            StreamOptionSupport.selection(videoId = "tt1:1:2", label = "S01E02"),
        )

        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun seekImmediatelyPersistsTargetResumeProgressAndResetsCompletion() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val store = FakeResumeStore()
        val viewModel = createViewModel(engine = engine, library = library, store = store)

        engine.setPositionOnly(580.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        engine.stateValue = engine.stateValue.copy(paused = true)
        assertEquals(listOf("tt1:1:1"), library.completed)

        viewModel.seekBy(-500.0)
        assertEquals(listOf(80.0), engine.seeks)
        assertTrue(store.saved.any { it.second == 80_000L })
        assertEquals(80_000L, library.progress.last().second)

        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)
        assertEquals(listOf("tt1:1:1", "tt1:1:1"), library.completed)
    }

    @Test
    fun positionFlowUpdatesWithoutEmittingControlState() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val store = FakeResumeStore()
        val viewModel = createViewModel(engine = engine, library = library, store = store)
        engine.setPositionOnly(30.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        val stateBefore = viewModel.engineState.value

        engine.setPositionOnly(42.5)
        assertEquals(42.5, viewModel.positionSeconds.value, 0.0)
        assertEquals(stateBefore, viewModel.engineState.value)

        viewModel.pause()
        assertEquals(42_500L, store.saved.last().second)
        assertEquals(42_500L, library.progress.last().second)
    }

    @Test
    fun seekBelowResumeThresholdClearsResumeAndLibraryProgress() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val store = FakeResumeStore(initialPositionMs = 120_000L)
        val viewModel = createViewModel(engine = engine, library = library, store = store)

        engine.setPositionOnly(120.0)
        val ready = EngineState(
            ready = true,
            paused = true,
            durationSeconds = 600.0,
        )
        engine.stateValue = ready
        viewModel.seekToFraction(0f)
        assertEquals(listOf(0.0), engine.seeks)
        assertTrue(store.cleared.isNotEmpty())
        assertEquals("tt1:1:1", library.cleared.last())
    }

    @Test
    fun periodicProgressWritesCoalesceWhilePauseFlushesImmediately() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val store = FakeResumeStore()
        val viewModel = createViewModel(engine = engine, library = library, store = store)

        engine.setPositionOnly(30.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        assertEquals(0, library.progress.size)

        repeat(2) {
            mainDispatcher.scheduler.advanceTimeBy(5_000)
            mainDispatcher.scheduler.runCurrent()
        }
        assertTrue(store.saved.any { it.second == 30_000L })
        assertEquals(0, library.progress.size)

        mainDispatcher.scheduler.advanceTimeBy(5_000)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(30_000L, library.progress.single().second)

        engine.setPositionOnly(40.0)
        viewModel.pause()
        assertEquals(40_000L, library.progress.last().second)
        assertEquals(40_000L, store.saved.last().second)
    }

    @Test
    fun seekingBackAfterNearEndSaveResetsCompletionMarker() {
        val engine = FakeEngine()
        val library = FakeLibrary()
        val viewModel = createViewModel(engine = engine, library = library)

        engine.setPositionOnly(580.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        engine.stateValue = engine.stateValue.copy(paused = true)
        assertEquals(listOf("tt1:1:1"), library.completed)

        engine.setPositionOnly(50.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )
        engine.stateValue = engine.stateValue.copy(paused = true)
        assertTrue(library.progress.any { it.first == "tt1:1:1" && it.second == 50_000L })

        engine.setPositionOnly(600.0)
        engine.stateValue = engine.stateValue.copy(
            paused = true,
            ended = true,
        )
        assertEquals(listOf("tt1:1:1", "tt1:1:1"), library.completed)
    }

    @Test
    fun playAndPauseAreIdempotentAndPlayReplaysEnded() {
        val engine = FakeEngine()
        val viewModel = createViewModel(engine = engine)
        engine.setPositionOnly(20.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = true,
            durationSeconds = 600.0,
        )

        viewModel.play()
        viewModel.play()
        assertEquals(listOf(false), engine.pauseCalls)

        viewModel.pause()
        viewModel.pause()
        assertEquals(listOf(false, true), engine.pauseCalls)

        engine.setPositionOnly(600.0)
        engine.stateValue = engine.stateValue.copy(
            paused = true,
            ended = true,
        )
        viewModel.play()
        assertEquals(2, engine.loadCalls)
        assertNull(engine.loadedOptions?.startSeconds)
    }

    @Test
    fun replayClearsStartPositionAndReloadsUrl() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 120_000L)
        val viewModel = createViewModel(engine = engine, store = store)

        engine.setPositionOnly(600.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = true,
            ended = true,
            durationSeconds = 600.0,
        )
        viewModel.togglePlay()

        assertEquals("https://stream.test/video.mkv", engine.loadedUrl)
        assertNull(engine.loadedOptions?.startSeconds)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun trackAndSpeedSelectionsDelegateToEngine() {
        val engine = FakeEngine()
        val viewModel = createViewModel(engine = engine)

        viewModel.selectSubtitleTrack(4)
        viewModel.selectSubtitleTrack(null)
        viewModel.selectAudioTrack(2)
        viewModel.setSpeed(1.5)

        assertEquals(listOf(4, null), engine.subtitleSelections)
        assertEquals(listOf(2), engine.audioSelections)
        assertEquals(listOf(1.5), engine.speeds)
    }

    @Test
    fun manualNextEpisodeWorksWhenAutoplayDisabledAndSavesProgress() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 0L)
        val library = FakeLibrary()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            store = store,
            library = library,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = {
                resolverCalls++
                next
            },
        )
        engine.setPositionOnly(30.5)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )

        viewModel.playNextEpisode()

        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals("https://next.test/video.mkv", engine.loadedUrl)
        assertEquals(2, engine.loadCalls)
        assertEquals(1, resolverCalls)
        assertTrue(store.saved.any { it.first == "resume_ms:tt1:1:1" && it.second == 30_500L })
        assertTrue(library.progress.any { it.first == "tt1:1:1" && it.second == 30_500L })
    }

    @Test
    fun manualNextSurvivesEndOfFileWhileResolverIsPending() {
        val engine = FakeEngine()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val pending = CompletableDeferred<PlaybackSelection?>()
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { pending.await() },
        )
        engine.setPositionOnly(590.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )

        viewModel.playNextEpisode()
        engine.stateValue = engine.stateValue.copy(ended = true, paused = true)

        assertTrue(viewModel.nextEpisodeLoading.value)
        pending.complete(next)
        assertFalse(viewModel.nextEpisodeLoading.value)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals("https://next.test/video.mkv", engine.loadedUrl)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun manualNextEpisodeIsIgnoredWithoutNextEpisodes() {
        val engine = FakeEngine()
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            resolveNext = {
                resolverCalls++
                null
            },
        )

        viewModel.playNextEpisode()

        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)
        assertEquals(1, engine.loadCalls)
        assertEquals(0, resolverCalls)
    }

    @Test
    fun manualNextSurfacesLoadingFailureAndSavesLatestProgress() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 0L)
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val pending = CompletableDeferred<PlaybackSelection?>()
        val viewModel = createViewModel(
            engine = engine,
            store = store,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { pending.await() },
        )
        engine.setPositionOnly(30.5)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
        )

        viewModel.playNextEpisode()
        assertTrue(viewModel.nextEpisodeLoading.value)
        assertNull(viewModel.nextEpisodeError.value)

        engine.setPositionOnly(60.5)
        pending.complete(next)

        assertFalse(viewModel.nextEpisodeLoading.value)
        assertNull(viewModel.nextEpisodeError.value)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertTrue(store.saved.any { it.first == "resume_ms:tt1:1:1" && it.second == 60_500L })
    }

    @Test
    fun manualNextReportsResolverFailure() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val failures = CompletableDeferred<PlaybackSelection?>()
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { failures.await() },
        )

        viewModel.playNextEpisode()
        assertTrue(viewModel.nextEpisodeLoading.value)
        failures.completeExceptionally(IllegalStateException("network"))

        assertFalse(viewModel.nextEpisodeLoading.value)
        assertEquals("Không chuyển được tập tiếp theo", viewModel.nextEpisodeError.value)
        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)
        assertEquals(1, engine.loadCalls)
    }

    @Test
    fun manualNextReportsWhenNoSourceFound() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val pending = CompletableDeferred<PlaybackSelection?>()
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { pending.await() },
        )

        viewModel.playNextEpisode()
        pending.complete(null)

        assertFalse(viewModel.nextEpisodeLoading.value)
        assertEquals("Không tìm thấy nguồn phát cho tập tiếp theo", viewModel.nextEpisodeError.value)
        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)
    }

    @Test
    fun prefetchesNextEpisodeAndReusesItForManualNext() {
        val engine = FakeEngine()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = {
                resolverCalls++
                next
            },
        )

        assertEquals(1, resolverCalls)
        assertEquals("tt1:1:1", viewModel.activeSelection.value.videoId)

        viewModel.playNextEpisode()

        assertEquals(1, resolverCalls)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals("https://next.test/video.mkv", engine.loadedUrl)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun manualNextAwaitsInFlightPrefetchWithoutResolvingTwice() {
        val engine = FakeEngine()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val pending = CompletableDeferred<PlaybackSelection?>()
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = {
                resolverCalls++
                pending.await()
            },
        )

        viewModel.playNextEpisode()
        assertTrue(viewModel.nextEpisodeLoading.value)

        pending.complete(next)

        assertFalse(viewModel.nextEpisodeLoading.value)
        assertEquals(1, resolverCalls)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun prefetchedNextSubtitlesAreAppliedWithoutRefetching() {
        val engine = FakeEngine()
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val nextSubtitle = subtitleOption("https://sub/next.srt", "vie", "Vietsub")
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val fetchedFor = mutableListOf<String>()
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { next },
            fetchSubtitlesOverride = { selected ->
                fetchedFor += selected.videoId
                if (selected.videoId == next.videoId) {
                    SubtitlesResult(listOf(nextSubtitle), emptyList())
                } else {
                    SubtitlesResult(emptyList(), emptyList())
                }
            },
        )

        assertEquals(listOf("tt1:1:1", "tt1:1:2"), fetchedFor)

        viewModel.playNextEpisode()

        assertEquals(listOf("tt1:1:1", "tt1:1:2"), fetchedFor)
        assertEquals("https://sub/next.srt", engine.subtitleCommands?.single()?.url)
        assertEquals(1, viewModel.subtitleCount.value)
    }

    @Test
    fun nextPrefetchIsClearedOnRelease() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val pending = CompletableDeferred<PlaybackSelection?>()
        var cancelled = false
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            resolveNext = {
                try {
                    pending.await()
                } catch (cancellation: CancellationException) {
                    cancelled = true
                    throw cancellation
                }
            },
        )

        viewModel.onBack()
        pending.complete(
            StreamOptionSupport.selection(videoId = "tt1:1:2", label = "S01E02"),
        )

        assertTrue(cancelled)
        assertEquals(1, engine.loadCalls)
        assertEquals(1, engine.releaseCalls)
    }

    @Test
    fun prefetchedSubtitlesAreCancelledOnRelease() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        val pendingSubtitle = CompletableDeferred<SubtitlesResult>()
        var subtitleCancelled = false
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = { next },
            fetchSubtitlesOverride = { selected ->
                if (selected.videoId == next.videoId) {
                    try {
                        pendingSubtitle.await()
                    } catch (cancellation: CancellationException) {
                        subtitleCancelled = true
                        throw cancellation
                    }
                } else {
                    SubtitlesResult(emptyList(), emptyList())
                }
            },
        )

        viewModel.onBack()

        assertTrue(subtitleCancelled)
        assertEquals(1, engine.releaseCalls)
    }

    @Test
    fun failedPrefetchFallsBackToFreshResolveForManualNext() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(false),
            resolveNext = {
                resolverCalls++
                if (resolverCalls == 1) error("offline")
                next
            },
        )

        assertEquals(1, resolverCalls)
        viewModel.playNextEpisode()

        assertEquals(2, resolverCalls)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun autoplayReusesCachedNextResolution() {
        val engine = FakeEngine()
        val initial = selection(emptyList()).copy(
            nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
        )
        val next = StreamOptionSupport.selection(
            videoId = "tt1:1:2",
            label = "S01E02",
            stream = StreamOptionSupport.streamOption("https://next.test/video.mkv"),
        )
        var resolverCalls = 0
        val viewModel = createViewModel(
            engine = engine,
            initialSelection = initial,
            autoPlayNext = flowOf(true),
            resolveNext = {
                resolverCalls++
                next
            },
        )

        engine.setPositionOnly(600.0)
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            durationSeconds = 600.0,
            ended = true,
        )

        assertEquals(1, resolverCalls)
        assertEquals("tt1:1:2", viewModel.activeSelection.value.videoId)
        assertEquals(2, engine.loadCalls)
    }

    @Test
    fun passesSubtitleStyleAndDefaultSpeedToEngine() {
        val engine = FakeEngine()
        val style = SubtitleStyle(
            fontSize = 70,
            fontFamily = "serif",
            color = "#FFFF66",
            outlineSize = 4.5,
            position = 80,
            bold = true,
            italic = true,
        )
        createViewModel(
            engine = engine,
            subtitleStyle = flowOf(style),
            defaultPlaybackSpeed = flowOf(1.5),
        )

        assertEquals(style, engine.loadedOptions?.subtitleStyle)
        assertEquals(1.5, engine.loadedOptions?.playbackSpeed!!, 0.001)
    }

    @Test
    fun retryPreservesUserSelectedSpeedInsteadOfDefault() {
        val engine = FakeEngine()
        val viewModel = createViewModel(
            engine = engine,
            defaultPlaybackSpeed = flowOf(1.0),
        )
        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            speed = 1.75,
            errorMessage = "network error",
        )

        viewModel.retry()

        assertEquals(1.75, engine.loadedOptions?.playbackSpeed!!, 0.001)
    }

    private fun createViewModel(
        engine: FakeEngine,
        store: FakeResumeStore = FakeResumeStore(),
        subtitles: List<SubtitleOption>? = listOf(subtitleOption("https://sub/en.srt", "eng", "English")),
        embeddedSubtitles: List<SubtitleOption> = emptyList(),
        initialSelection: PlaybackSelection = selection(embeddedSubtitles),
        library: PlaybackLibrary = PlaybackLibrary.NoOp,
        autoPlayNext: Flow<Boolean> = flowOf(true),
        subtitleStyle: Flow<SubtitleStyle> = flowOf(SubtitleStyle()),
        defaultPlaybackSpeed: Flow<Double> = flowOf(1.0),
        resolveNext: suspend (PlaybackSelection) -> PlaybackSelection? = { null },
        fetchSubtitlesOverride: (suspend (PlaybackSelection) -> SubtitlesResult)? = null,
    ): PlayerViewModel = PlayerViewModel(
        selection = initialSelection,
        fetchSubtitlesFor = { selected ->
            if (fetchSubtitlesOverride != null) {
                fetchSubtitlesOverride(selected)
            } else {
                if (subtitles == null) error("subtitle source failed")
                SubtitlesResult(subtitles, emptyList())
            }
        },
        subtitleLanguage = flowOf("vie"),
        resumeStore = store,
        engine = engine,
        library = library,
        autoPlayNext = autoPlayNext,
        subtitleStyle = subtitleStyle,
        defaultPlaybackSpeed = defaultPlaybackSpeed,
        resolveNextSelection = resolveNext,
    )

    private fun selection(embeddedSubtitles: List<SubtitleOption>) = PlaybackSelection(
        mediaId = "tt1",
        mediaType = "series",
        mediaTitle = "Test Show",
        episodeLabel = "S01E01",
        artStyle = ArtStyle.AmberNight,
        backdropUrl = null,
        videoId = "tt1:1:1",
        stream = StreamOption(
            addonName = "TorBox",
            stream = Stream(
                name = "TorBox 1080p",
                url = "https://stream.test/video.mkv",
                headers = mapOf("Authorization" to "Bearer legacy"),
                behaviorHints = StreamBehaviorHints(
                    proxyHeaders = ProxyHeaders(request = mapOf("Authorization" to "Bearer proxy")),
                ),
            ),
            index = 0,
        ),
        subtitles = embeddedSubtitles,
    )

    private fun subtitleOption(url: String, lang: String, label: String) =
        SubtitleOption("Sub", Subtitle(url = url, lang = lang, label = label))

    private class FakeEngine : PlayerEngine {
        private val mutableState = MutableStateFlow(EngineState())
        override val state: StateFlow<EngineState> = mutableState
        private val mutablePosition = MutableStateFlow(0.0)
        override val positionSeconds: StateFlow<Double> = mutablePosition

        var stateValue: EngineState
            get() = mutableState.value
            set(value) {
                mutableState.value = value
            }

        fun setPositionOnly(seconds: Double) {
            mutablePosition.value = seconds
        }

        var retryable = true
        override val canRetry: Boolean get() = retryable

        var loadedUrl: String? = null
        var loadedOptions: MpvOptions? = null
        var loadedSlang: String? = null
        var loadCalls = 0
        var subtitleCommands: List<SubtitleCommand>? = null
        val seeks = mutableListOf<Double>()
        val pauseCalls = mutableListOf<Boolean>()
        val subtitleSelections = mutableListOf<Int?>()
        val audioSelections = mutableListOf<Int>()
        val speeds = mutableListOf<Double>()
        var releaseCalls = 0

        override fun load(url: String, options: MpvOptions, slang: String?) {
            loadCalls++
            loadedUrl = url
            loadedOptions = options
            loadedSlang = slang
            mutablePosition.value = options.startSeconds ?: 0.0
            stateValue = EngineState(
                ready = false,
                paused = true,
                buffering = true,
            )
        }

        override fun setSubtitles(commands: List<SubtitleCommand>) {
            subtitleCommands = commands
        }

        override fun attachSurface(surface: Surface) = Unit

        override fun setSurfaceSize(width: Int, height: Int) = Unit

        override fun detachSurface() = Unit

        override fun setPaused(paused: Boolean) {
            pauseCalls += paused
            stateValue = stateValue.copy(paused = paused)
        }

        override fun seekTo(seconds: Double) {
            seeks += seconds
            mutablePosition.value = seconds
        }

        override fun selectSubtitleTrack(id: Int?) {
            subtitleSelections += id
            stateValue = stateValue.copy(selectedSubtitleId = id)
        }

        override fun selectAudioTrack(id: Int) {
            audioSelections += id
            stateValue = stateValue.copy(selectedAudioId = id)
        }

        override fun setSpeed(speed: Double) {
            speeds += speed
            stateValue = stateValue.copy(speed = speed)
        }

        override fun release() {
            releaseCalls++
        }
    }

    private class FakeLibrary : PlaybackLibrary {
        val started = mutableListOf<String>()
        val progress = mutableListOf<Pair<String, Long>>()
        val completed = mutableListOf<String>()
        val cleared = mutableListOf<String>()

        override fun recordStarted(selection: PlaybackSelection, durationMs: Long) {
            started += selection.videoId
        }

        override fun recordProgress(selection: PlaybackSelection, positionMs: Long, durationMs: Long) {
            progress += selection.videoId to positionMs
        }

        override fun recordCompleted(selection: PlaybackSelection, durationMs: Long) {
            completed += selection.videoId
        }

        override fun clearProgress(selection: PlaybackSelection) {
            cleared += selection.videoId
        }
    }

    private class FakeResumeStore(initialPositionMs: Long = 0L) : ResumePositionStore {
        var loadResult = initialPositionMs
        val saved = mutableListOf<Pair<String, Long>>()
        val cleared = mutableListOf<String>()

        override suspend fun load(key: String): Long = loadResult

        override fun saveAsync(key: String, positionMs: Long) {
            saved += key to positionMs
        }

        override fun clearAsync(key: String) {
            cleared += key
        }
    }
}
