package com.cliuwu.app.ui

import android.view.Surface
import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.addon.ProxyHeaders
import com.cliuwu.app.data.addon.Stream
import com.cliuwu.app.data.addon.StreamBehaviorHints
import com.cliuwu.app.data.addon.Subtitle
import com.cliuwu.app.data.catalog.StreamOption
import com.cliuwu.app.data.local.ResumePositionStore
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.SubtitleOption
import com.cliuwu.app.data.repository.SubtitlesResult
import com.cliuwu.app.player.EngineState
import com.cliuwu.app.player.MpvOptions
import com.cliuwu.app.player.PlayerEngine
import com.cliuwu.app.player.SubtitleCommand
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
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

        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            positionSeconds = 3.0,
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

        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            positionSeconds = 30.5,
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

        engine.stateValue = EngineState(
            ready = true,
            paused = false,
            positionSeconds = 580.0,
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

        engine.stateValue = EngineState(
            ready = false,
            paused = true,
            positionSeconds = 45.0,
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
    fun replayClearsStartPositionAndReloadsUrl() {
        val engine = FakeEngine()
        val store = FakeResumeStore(initialPositionMs = 120_000L)
        val viewModel = createViewModel(engine = engine, store = store)

        engine.stateValue = EngineState(
            ready = true,
            paused = true,
            ended = true,
            positionSeconds = 600.0,
            durationSeconds = 600.0,
        )
        viewModel.togglePlay()

        assertEquals("https://stream.test/video.mkv", engine.loadedUrl)
        assertNull(engine.loadedOptions?.startSeconds)
        assertEquals(2, engine.loadCalls)
    }

    private fun createViewModel(
        engine: FakeEngine,
        store: FakeResumeStore = FakeResumeStore(),
        subtitles: List<SubtitleOption>? = listOf(subtitleOption("https://sub/en.srt", "eng", "English")),
        embeddedSubtitles: List<SubtitleOption> = emptyList(),
    ): PlayerViewModel = PlayerViewModel(
        selection = selection(embeddedSubtitles),
        fetchSubtitlesFor = {
            if (subtitles == null) error("subtitle source failed")
            SubtitlesResult(subtitles, emptyList())
        },
        subtitleLanguage = flowOf("vie"),
        resumeStore = store,
        engine = engine,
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

        var stateValue: EngineState
            get() = mutableState.value
            set(value) { mutableState.value = value }

        var retryable = true
        override val canRetry: Boolean get() = retryable

        var loadedUrl: String? = null
        var loadedOptions: MpvOptions? = null
        var loadedSlang: String? = null
        var loadCalls = 0
        var subtitleCommands: List<SubtitleCommand>? = null
        val seeks = mutableListOf<Double>()
        val pauseCalls = mutableListOf<Boolean>()
        var releaseCalls = 0

        override fun load(url: String, options: MpvOptions, slang: String?) {
            loadCalls++
            loadedUrl = url
            loadedOptions = options
            loadedSlang = slang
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
        }

        override fun release() {
            releaseCalls++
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
