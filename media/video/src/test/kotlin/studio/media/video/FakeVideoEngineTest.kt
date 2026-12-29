package studio.media.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val FRAMES = 120
private const val LAST = FRAMES - 1

@Suppress("MagicNumber") // Frames and milliseconds of made-up films.
internal class FakeVideoEngineTest {
    private val clip = film("yard")
    private var now = 0L
    private val engine = FakeVideoEngine({ now })

    private fun film(
        id: String,
        frames: Int = FRAMES,
    ) = ClipRef(AssetId(id), hasSmall = true, hasLarge = false, frameCount = frames, fps = 24)

    @Test
    fun openPlayTwoSecondsPauseStepBackThreeSeekClose() {
        val playback = engine.open(clip)
        assertEquals(PlaybackState.Ready, playback.state.value)
        playback.play()
        now += 2_000
        assertEquals(48, playback.frame())
        playback.pause()
        now += 1_000
        assertEquals(PlaybackState.Paused(48), playback.state.value)
        playback.step(-3)
        assertEquals(PlaybackState.Paused(45), playback.state.value)
        playback.seekTo(73)
        assertEquals(73, playback.frame())
        playback.close()
        playback.play()
        playback.step(1)
        playback.seekTo(0)
        now += 2_000
        assertEquals(73, playback.frame())
        assertEquals(PlaybackState.Paused(73), playback.state.value)
    }

    @Test
    fun theStateFlowTellsChangesOnlyAndTheLastFrameIsHeldToItsEnd() =
        runBlocking {
            val playback = engine.open(clip)
            val states = mutableListOf<PlaybackState>()
            val watcher = launch(Dispatchers.Unconfined) { playback.state.collect(states::add) }
            playback.play()
            for (ms in 1L until 5_000) {
                now = ms
                assertEquals((ms * 24 / 1_000).toInt(), playback.frame())
            }
            now = 5_000
            engine.poll()
            assertEquals(listOf(PlaybackState.Ready, PlaybackState.Playing, PlaybackState.Ended), states)
            assertEquals(LAST, playback.frame())
            playback.play()
            assertEquals(0, playback.frame())
            watcher.cancel()
        }

    @Test
    fun halfSpeedStaysExactHoweverOftenItIsAsked() {
        val playback = engine.open(clip.copy(fps = 25))
        playback.play()
        playback.speed(0.5f)
        for (ms in 1L..800) {
            now = ms
            assertEquals((ms / 80).toInt(), playback.frame())
        }
        playback.speed(Float.NaN)
        playback.speed(1f)
        now += 40
        assertEquals(11, playback.frame())
    }

    @Test
    fun everyFrameIsHeldInsideTheClipAndAPlayingClipPlaysOnAfterASeek() {
        val playback = engine.open(clip)
        playback.step(Int.MAX_VALUE)
        assertEquals(LAST, playback.frame())
        playback.step(Int.MAX_VALUE)
        assertEquals(LAST, playback.frame())
        playback.step(Int.MIN_VALUE)
        assertEquals(0, playback.frame())
        playback.play()
        playback.seekTo(48)
        now += 1_000
        assertEquals(72, playback.frame())
        assertEquals(PlaybackState.Playing, playback.state.value)
        now = Long.MAX_VALUE
        assertEquals(LAST, playback.frame())
    }

    @Test
    fun numbersNoFilmCanHaveFailWithoutAnException() {
        for (bad in listOf(clip.copy(frameCount = 0), clip.copy(fps = -1))) {
            val playback = engine.open(bad)
            playback.play()
            playback.step(1)
            playback.next(clip)
            now += 1_000
            assertEquals(0, playback.frame())
            assertIs<PlaybackState.Failed>(playback.state.value)
        }
    }

    @Test
    fun aRoleClosesOnlyItsOwnClip() {
        val engine = FakeVideoEngine({ now }, decoders = 2)
        val main = engine.open(clip)
        val second = engine.open(film("yard-b"), ClipRole.SECOND)
        main.play()
        second.play()
        now += 1_000
        assertEquals(main.frame(), second.frame())
        engine.open(film("gate"), ClipRole.SECOND)
        now += 1_000
        assertEquals(48, main.frame())
        assertEquals(24, second.frame())
        assertEquals(PlaybackState.Paused(24), second.state.value)
    }

    @Test
    fun withoutASecondDecoderTheSecondTakeRunsOnAsStills() {
        val main = engine.open(clip).apply { attach() }
        val second = engine.open(film("yard-b"), ClipRole.SECOND).apply { attach() }
        main.play()
        second.play()
        assertTrue(main.live.value)
        assertFalse(second.live.value)
        engine.permit(2)
        assertTrue(second.live.value)
        engine.permit(0)
        assertFalse(main.live.value)
        now += 1_000
        assertEquals(24, main.frame())
        assertEquals(24, second.frame())
        assertEquals(PlaybackState.Playing, main.state.value)
        engine.permit(1)
        main.close()
        assertFalse(main.live.value)
        assertTrue(second.live.value)
    }

    @Test
    fun aPictureIsLiveFromItsFirstFrameUntilItsSurfaceGoes() {
        val playback = FakeVideoEngine({ now }, instant = false).open(clip)
        playback.attach()
        playback.play()
        assertFalse(playback.live.value)
        playback.ready()
        assertTrue(playback.live.value)
        assertEquals(PlaybackState.Playing, playback.state.value)
        playback.detach()
        assertFalse(playback.live.value)
        playback.attach()
        playback.fail("GONE")
        assertFalse(playback.live.value)
        assertEquals(PlaybackState.Failed("GONE"), playback.state.value)
    }

    @Test
    fun theClipThatWaitsIsTakenOverWithItsPicture() {
        engine.permit(2)
        val before = engine.open(film("reel-1"))
        val waiting = engine.open(film("reel-2"), ClipRole.NEXT).apply { attach() }
        val shown = engine.open(film("reel-2"))
        assertSame(waiting, shown)
        assertTrue(shown.live.value)
        assertNull(engine.at(ClipRole.NEXT))
        before.play()
        assertEquals(PlaybackState.Ready, before.state.value)
        assertSame(shown, engine.at(ClipRole.MAIN))
    }

    @Test
    fun aWaitingLoopFinishesItsPassAndGivesWay() {
        val call = engine.sequence(film("waits", 48), loop = true)
        call.play()
        now = 5_000
        assertEquals(24, call.frame())
        call.next(film("answers", 24))
        call.next(film("listens", 24), loop = true)
        now = 5_999
        assertEquals(47, call.frame())
        assertEquals(AssetId("waits"), call.current.value)
        now = 6_000
        assertEquals(0, call.frame())
        assertEquals(AssetId("answers"), call.current.value)
        now = 17_500
        assertEquals(12, call.frame())
        assertEquals(AssetId("listens"), call.current.value)
        assertEquals(PlaybackState.Playing, call.state.value)
    }

    @Test
    fun aPieceThatComesAfterTheEndBeginsAtOnceAndAPausedRowWaits() {
        val call = engine.sequence(film("speaks", 24))
        call.play()
        now = 9_000
        engine.poll()
        assertEquals(PlaybackState.Ended, call.state.value)
        call.next(film("goes", 24))
        assertEquals(PlaybackState.Playing, call.state.value)
        assertEquals(AssetId("goes"), call.current.value)
        call.pause()
        call.next(film("back", 24))
        now += 9_000
        assertEquals(PlaybackState.Paused(0), call.state.value)
        assertEquals(AssetId("goes"), call.current.value)
        call.next(film("bad", 0))
        assertIs<PlaybackState.Failed>(call.state.value)
    }
}
