package studio.apps.evidence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.clip.ClipViewer
import studio.apps.evidence.clip.ClipViewer.Companion.POSTER
import studio.apps.evidence.clip.FilmStrip
import studio.apps.evidence.clip.StepControls
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.FrameClock
import kotlin.test.Test
import kotlin.test.assertEquals

class FilmStripTest {
    private val clip = ClipRef(AssetId("sample"), true, false, 240, 24)
    private val playback = FakeVideoEngine { 0L }.open(clip)
    private val engine = object : VideoEngine {
        override fun open(clip: ClipRef) = playback
    }
    private val viewer = ClipViewer(engine, clip)
    private val strip = FilmStrip(clip)
    private val buttons = StepControls(playback)

    @Test
    fun dragPublishesNoViewerChangesAndCommitsExactFrameOnLift() = runBlocking {
        viewer.drawFrame(0)
        viewer.togglePlay()
        var updates = 0
        val ui = launch(Dispatchers.Unconfined) { viewer.state.collect { updates++ } }
        val player = launch(Dispatchers.Unconfined) { viewer.playbackState.collect { updates++ } }
        try {
            assertEquals(2, updates)
            for (cell in 0 until clip.frameCount) {
                strip.drag(cell * 2f + 1f, 480f)
                assertEquals(cell, strip.drawLine(viewer.drawFrame()))
            }
            strip.drag(77.5f, 480f)
            assertEquals(38, strip.drawLine(viewer.drawFrame()))
            assertEquals(2, updates)
            strip.lift(buttons::seek)
            strip.lift { error("double commit") }
            assertEquals(38, strip.drawLine(21))
            assertEquals(38, viewer.drawFrame())
            assertEquals(38, strip.drawLine(viewer.drawFrame()))
            assertEquals(PlaybackState.Paused(38), viewer.playbackState.value)
            assertEquals(39, strip.drawLine(39))
        } finally {
            ui.cancel()
            player.cancel()
            viewer.close()
        }
    }

    @Test
    fun beforeThePictureAndAfterFailureTheStripKeepsItsOwnPosition() {
        assertEquals(0, strip.drawLine(POSTER))
        strip.drag(480f, 480f)
        assertEquals(239, strip.drawLine(POSTER))
        strip.drag(Float.NaN, 480f)
        strip.drag(0f, 0f)
        assertEquals(239, strip.drawLine(POSTER))
        strip.cancel()
        strip.lift { error("cancelled") }
        assertEquals(23, strip.drawLine(23))
        assertEquals(23, strip.drawLine(POSTER))
        strip.drag(-1f, 480f)
        strip.lift { assertEquals(0, it) }
        assertEquals(0, strip.drawLine(POSTER))
        assertEquals(POSTER, FilmStrip(clip.copy(frameCount = 0)).drawLine(0))
        viewer.close()
    }

    @Test
    fun tenHeldTicksMoveTenFramesAndReleaseStopsRepeats() {
        viewer.drawFrame(0)
        viewer.togglePlay()
        buttons.hold(forward = true)
        repeat(10) { buttons.tick() }
        buttons.release()
        buttons.tick()
        assertEquals(10, viewer.drawFrame())
        buttons.hold(forward = false)
        repeat(12) { buttons.tick() }
        assertEquals(0, viewer.drawFrame())
        buttons.seek(238)
        buttons.tick()
        assertEquals(238, viewer.drawFrame())
        buttons.hold(forward = true)
        repeat(2) { buttons.tick() }
        assertEquals(239, viewer.drawFrame())
        viewer.close()
    }

    @Test
    fun displayHundredthsAgreeWithTheClockAcrossAllThreeRates() {
        for (fps in listOf(24, 25, 30)) {
            val clock = FrameClock(120 * fps, fps)
            for (frame in 0 until clock.frameCount) {
                assertEquals(clock.millisAt(frame) / 10L, buttons.hundredths(frame, fps))
            }
        }
        assertEquals(0L, buttons.hundredths(POSTER, 24))
        assertEquals(0L, buttons.hundredths(1, 0))
        viewer.close()
    }
}
