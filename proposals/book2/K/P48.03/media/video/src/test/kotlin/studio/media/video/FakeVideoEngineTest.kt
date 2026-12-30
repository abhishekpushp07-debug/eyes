package studio.media.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FakeVideoEngineTest {
    private val clip = ClipRef(AssetId("sample"), hasSmall = true, hasLarge = false, frameCount = 120, fps = 24)
    private var now = 0L
    private val engine = FakeVideoEngine { now }

    @Test
    fun openPlayPauseStepSeekClose() {
        val p = engine.open(clip)
        assertEquals(PlaybackState.Ready, p.state.value)
        assertEquals(0, p.frame())
        p.play()
        now += 2_000
        assertEquals(48, p.frame())
        p.pause()
        now += 1_000
        assertEquals(PlaybackState.Paused(48), p.state.value)
        assertEquals(48, p.frame())
        p.step(-3)
        assertEquals(45, p.frame())
        p.seekTo(73)
        assertEquals(73, p.frame())
        p.close()
        p.play()
        p.step(1)
        p.seekTo(0)
        now += 2_000
        assertEquals(73, p.frame())
        assertEquals(PlaybackState.Paused(73), p.state.value)
    }

    @Test
    fun noProgressEmissionsAndLastFrameIsHeldForItsWholeInterval() = runBlocking {
        val p = engine.open(clip)
        val states = mutableListOf<PlaybackState>()
        val observer = launch(Dispatchers.Unconfined) { p.state.collect { states.add(it) } }
        p.play()
        for (ms in 1L until 5_000) {
            now = ms
            assertEquals((ms * 24 / 1_000).toInt(), p.frame())
        }
        assertEquals(listOf<PlaybackState>(PlaybackState.Ready, PlaybackState.Playing), states)
        now = 5_000
        assertEquals(119, p.frame())
        assertEquals(PlaybackState.Ended, states.last())
        assertEquals(3, states.size)
        observer.cancel()
        p.play()
        assertEquals(0, p.frame())
    }

    @Test
    fun fractionalTimeSurvivesPauseAndSpeedChanges() {
        val p = engine.open(clip.copy(fps = 25))
        p.play()
        now = 15
        p.speed(0.5f)
        now += 49
        p.pause()
        assertEquals(0, p.frame())
        now += 99
        p.play()
        now += 1
        assertEquals(1, p.frame())
        p.speed(Float.NaN)
        now += 80
        p.speed(1f)
        now += 40
        assertEquals(3, p.frame())
        p.seekTo(7)
        now += 40
        assertEquals(8, p.frame())
    }

    @Test
    fun boundsAndReplacementFreezeTheOldPlayback() {
        val p = engine.open(clip.copy(fps = 30))
        p.play()
        now += 1_000
        p.step(Int.MAX_VALUE)
        assertEquals(PlaybackState.Paused(119), p.state.value)
        p.step(Int.MIN_VALUE)
        assertEquals(0, p.frame())
        p.seekTo(Int.MAX_VALUE)
        assertEquals(119, p.frame())
        p.seekTo(-1)
        p.play()
        now += 100
        val next = engine.open(clip)
        p.close()
        next.play()
        now = Long.MAX_VALUE
        assertEquals(3, p.frame())
        assertEquals(119, next.frame())
        assertEquals(PlaybackState.Ended, next.state.value)
    }

    @Test
    fun fallbackKeepsTheEvidenceFrameAndClock() {
        val p = engine.open(clip.copy(hasLarge = true))
        p.play()
        now = 1_500
        assertNull(engine.stillFrame())
        engine.loseDecoder()
        assertEquals(12 + 24, p.frame())
        assertEquals(24, engine.stillFrame())
        now += 42
        assertEquals(48, engine.stillFrame())
        assertEquals(37, p.frame())
        assertEquals(PlaybackState.Playing, p.state.value)
        p.step(-2)
        assertEquals(PlaybackState.Paused(35), p.state.value)
        assertEquals(24, engine.stillFrame())
        p.close()
        assertNull(engine.stillFrame())
        val offline = engine.open(clip.copy(hasSmall = false))
        offline.seekTo(119)
        assertEquals(96, engine.stillFrame())
        assertEquals(119, offline.frame())
    }

    @Test
    fun anEndObserverCanReplacePlaybackDuringSampling() = runBlocking {
        val offline = clip.copy(hasSmall = false, fps = 25)
        val commands = listOf<(ClipPlayback) -> Unit>(
            { assertNull(engine.stillFrame()) }, { it.play() }, { it.seekTo(3) }, { it.step(-1) },
        )
        for (command in commands) {
            val old = engine.open(offline)
            lateinit var fresh: ClipPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended) {
                        fresh = engine.open(offline)
                        fresh.seekTo(13)
                    }
                }
            }
            old.play()
            now += 4_800
            command(old)
            observer.cancel()
            assertEquals(PlaybackState.Ended, old.state.value)
            assertEquals(119, old.frame())
            assertEquals(13, fresh.frame())
            assertEquals(25, engine.stillFrame())
        }
    }

    @Test
    fun pauseCannotStopAReplayStartedByAnEndObserver() = runBlocking {
        val p = engine.open(clip)
        val observer = launch(Dispatchers.Unconfined) {
            p.state.collect { if (it == PlaybackState.Ended) p.play() }
        }
        p.play()
        now = 5000
        try {
            p.pause()
        } finally {
            observer.cancel()
        }
        assertEquals(PlaybackState.Playing, p.state.value)
        assertEquals(0, p.frame())
        now += 1125
        p.pause()
        assertEquals(PlaybackState.Paused(27), p.state.value)
        p.close()
    }

    @Test
    fun closingThePreviousClipCannotDisplaceANewerOpen() = runBlocking {
        val old = engine.open(clip)
        old.play()
        val observer = launch(Dispatchers.Unconfined) {
            old.state.collect {
                if (it is PlaybackState.Paused) engine.open(clip.copy(hasSmall = false, fps = 25)).seekTo(13)
            }
        }
        val superseded = engine.open(clip)
        observer.cancel()
        superseded.seekTo(9)
        assertEquals(0, superseded.frame())
        assertEquals(25, engine.stillFrame())
    }

    @Test
    fun invalidMetadataFailsWithoutAdvancing() {
        for (bad in listOf(clip.copy(frameCount = 0), clip.copy(fps = -1))) {
            val p = engine.open(bad)
            p.play()
            p.step(1)
            p.seekTo(1)
            now += 1_000
            assertEquals(PlaybackState.Failed("INVALID_CLIP"), p.state.value)
            assertEquals(0, p.frame())
            p.close()
        }
    }
}
