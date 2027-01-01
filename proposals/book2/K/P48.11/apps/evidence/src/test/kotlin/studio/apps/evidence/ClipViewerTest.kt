package studio.apps.evidence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.clip.ClipResume
import studio.apps.evidence.clip.ClipViewer
import studio.apps.evidence.clip.ClipViewer.Companion.POSTER
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClipViewerTest {
    private val clip = ClipRef(AssetId("sample"), true, false, 360, 24)
    private var now = 0L
    private val fake = FakeVideoEngine { now }
    private var opens = 0
    private var closes = 0
    private val engine = object : VideoEngine {
        override fun open(clip: ClipRef): ClipPlayback {
            opens++
            val owner = fake.open(clip)
            return object : ClipPlayback by owner {
                override fun close() {
                    closes++
                    owner.close()
                }
            }
        }
    }

    @Test
    fun readyIsNotTheFirstPresentedFrame() {
        val viewer = ClipViewer(engine, clip)
        assertEquals(PlaybackState.Ready, viewer.playbackState.value)
        viewer.togglePlay()
        now = 1_000
        assertEquals(POSTER, viewer.drawFrame())
        assertEquals(POSTER, viewer.drawFrame(1))
        assertEquals(0, viewer.drawFrame(0))
        assertEquals(0, viewer.drawFrame())
        viewer.close()
    }

    @Test
    fun delayedReadySeeksOnceAndFailureReturnsToPoster() {
        val status = MutableStateFlow<PlaybackState>(PlaybackState.Opening)
        val source = fake.open(clip)
        var seeks = 0
        val delayed = object : VideoEngine {
            override fun open(clip: ClipRef) = object : ClipPlayback by source {
                override val state = status
                override fun seekTo(frame: Int) {
                    seeks++
                    source.seekTo(frame)
                }
            }
        }
        val viewer = ClipViewer(delayed, clip, ClipResume(clip, 37))
        assertEquals(0, seeks)
        assertEquals(POSTER, viewer.drawFrame(37))
        status.value = PlaybackState.Ready
        repeat(2) { viewer.onReady() }
        assertEquals(1, seeks)
        assertEquals(POSTER, viewer.drawFrame(0))
        assertEquals(37, viewer.drawFrame(37))
        status.value = PlaybackState.Failed("synthetic")
        assertEquals(POSTER, viewer.drawFrame())
        assertEquals(37, viewer.resumePoint().frame)
        viewer.close()
    }

    @Test
    fun tenSecondsAt120HzDoNotPublishProgressAboveDraw() = runBlocking {
        val viewer = ClipViewer(engine, clip)
        assertEquals(0, viewer.drawFrame(0))
        var controls = 0
        var transitions = 0
        val ui = launch(Dispatchers.Unconfined) { viewer.state.collect { controls++ } }
        val player = launch(Dispatchers.Unconfined) { viewer.playbackState.collect { transitions++ } }
        try {
            viewer.togglePlay()
            assertEquals(1, controls)
            assertEquals(2, transitions)
            for (tick in 1..1_200) {
                now = tick * 1_000L / 120
                assertEquals((now * 24 / 1_000).toInt(), viewer.drawFrame())
            }
            assertEquals(240, viewer.resumePoint().frame)
            assertEquals(1, controls)
            assertEquals(2, transitions)
            viewer.togglePlay()
            assertEquals(3, transitions)
        } finally {
            ui.cancel()
            player.cancel()
            viewer.close()
        }
    }

    @Test
    fun closeOnceAndResumeLastDrawEvenIfTimeAdvancedBeforeClose() {
        val viewer = ClipViewer(engine, clip)
        viewer.drawFrame(0)
        viewer.togglePlay()
        now = 1_560
        assertEquals(37, viewer.drawFrame())
        now = 2_000
        viewer.close()
        val reopened = ClipViewer(engine, clip.copy(hasLarge = true), viewer.resumePoint())
        viewer.close()
        assertEquals(1, closes)
        assertEquals(POSTER, viewer.drawFrame(37))
        assertEquals(POSTER, reopened.drawFrame())
        assertEquals(POSTER, reopened.drawFrame(0))
        assertEquals(37, reopened.drawFrame(37))
        reopened.togglePlay()
        now += 1_000
        assertEquals(61, reopened.drawFrame())
        reopened.close()
        assertEquals(2, closes)
    }

    @Test
    fun failedCloseKeepsViewerRetiredAndOnlyExplicitRetriesReachPlayback() {
        lateinit var viewer: ClipViewer
        val source = fake.open(clip)
        val failing = object : VideoEngine {
            override fun open(clip: ClipRef) = object : ClipPlayback by source {
                override fun close() {
                    closes++
                    if (closes <= 3) viewer.close()
                    source.close()
                    if (closes <= 2) error("refund")
                }
            }
        }
        viewer = ClipViewer(failing, clip)
        viewer.drawFrame(0)
        viewer.togglePlay()
        now = 1_125
        assertEquals(27, viewer.drawFrame())
        val controls = viewer.state.value
        repeat(2) { attempt ->
            assertEquals("refund", assertFailsWith<IllegalStateException> { viewer.close() }.message)
            assertEquals(attempt + 1, closes)
            viewer.tap()
            viewer.toggleWords()
            viewer.toggleSpeed()
            viewer.togglePlay()
            assertEquals(controls, viewer.state.value)
            assertEquals(POSTER, viewer.drawFrame(27))
            assertEquals(27, viewer.resumePoint().frame)
        }
        viewer.close()
        viewer.close()
        assertEquals(3, closes)
    }

    @Test
    fun closingAtEndDiscardsTheReturningFrame() = closeAtEnd { assertEquals(POSTER, it.drawFrame()) }

    @Test
    fun closingAtEndDiscardsTheReturningSpeedChange() = closeAtEnd { it.toggleSpeed() }

    private fun closeAtEnd(command: (ClipViewer) -> Unit) = runBlocking {
        val viewer = ClipViewer(engine, clip)
        viewer.drawFrame(0)
        viewer.togglePlay()
        now = 1_125
        assertEquals(27, viewer.drawFrame())
        val controls = viewer.state.value
        val observer = launch(Dispatchers.Unconfined) {
            viewer.playbackState.collect { if (it == PlaybackState.Ended) viewer.close() }
        }
        try {
            now = 15_000
            command(viewer)
            assertEquals(1, closes)
            assertEquals(27, viewer.resumePoint().frame)
            assertEquals(controls, viewer.state.value)
        } finally {
            observer.cancel()
            viewer.close()
        }
    }

    @Test
    fun rejectBookmarksOutsideThisTimeline() {
        for (old in listOf(
            ClipResume(clip.copy(assetId = AssetId("other")), 7),
            ClipResume(clip.copy(frameCount = 359), 7),
            ClipResume(clip.copy(fps = 25), 7),
            ClipResume(clip, -1),
            ClipResume(clip, 360),
        )) {
            val viewer = ClipViewer(engine, clip, old)
            assertEquals(0, viewer.drawFrame(0))
            viewer.close()
        }
    }

    @Test
    fun defaultWordsAndIndependentToggles() {
        val viewer = ClipViewer(engine, clip)
        assertTrue(viewer.state.value.words)
        assertTrue(viewer.state.value.controls)
        viewer.tap()
        assertFalse(viewer.state.value.controls)
        assertTrue(viewer.state.value.words)
        viewer.toggleWords()
        viewer.tap()
        assertTrue(viewer.state.value.controls)
        assertFalse(viewer.state.value.words)
        viewer.drawFrame(0)
        viewer.togglePlay()
        viewer.toggleSpeed()
        assertTrue(viewer.state.value.halfSpeed)
        now += 1_000
        assertEquals(12, viewer.drawFrame())
        viewer.toggleSpeed()
        now += 1_000
        assertEquals(36, viewer.drawFrame())
        viewer.togglePlay()
        now += 1_000
        assertEquals(36, viewer.drawFrame())
        viewer.close()
    }

    @Test
    fun holdsFinalPictureWithoutLoopOrNextClip() {
        val viewer = ClipViewer(engine, clip)
        viewer.drawFrame(0)
        viewer.togglePlay()
        now = 15_000
        assertEquals(359, viewer.drawFrame())
        assertEquals(PlaybackState.Ended, viewer.playbackState.value)
        now += 30_000
        assertEquals(359, viewer.drawFrame())
        assertEquals(1, opens)
        viewer.close()
        val again = ClipViewer(engine, clip, viewer.resumePoint())
        assertEquals(359, again.drawFrame(359))
        again.close()
    }

    @Test
    fun twoDimensionalFallbackKeepsEvidenceFrameAndReleasesOwner() {
        val viewer = ClipViewer(engine, clip)
        viewer.drawFrame(0)
        viewer.togglePlay()
        now = 1_500
        fake.loseDecoder()
        assertEquals(36, viewer.drawFrame())
        assertEquals(24, fake.stillFrame())
        viewer.close()
        assertNull(fake.stillFrame())
        val stills = ClipViewer(engine, clip.copy(hasSmall = false), viewer.resumePoint())
        assertEquals(36, stills.drawFrame(36))
        assertEquals(24, fake.stillFrame())
        stills.close()
        assertNull(fake.stillFrame())
    }

    @Test
    fun invalidClipStaysCoveredAndCanClose() {
        val viewer = ClipViewer(engine, clip.copy(frameCount = 0))
        assertTrue(viewer.playbackState.value is PlaybackState.Failed)
        assertEquals(POSTER, viewer.drawFrame(0))
        viewer.close()
        assertEquals(1, closes)
    }
}
