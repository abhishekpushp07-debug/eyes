package studio.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.media.audio.ClipPhase
import studio.media.audio.ClipPlayer
import studio.media.audio.ClipSpeed
import studio.media.audio.ClipTransport
import studio.media.image.PackKey
import kotlin.test.Test
import kotlin.test.assertEquals

// Transport event counts and millisecond positions specify the test timeline.
@Suppress("MagicNumber")
class ClipPlayerTest {
    private val first = checkNotNull(PackKey.parse("pack://mini/one"))
    private val second = checkNotNull(PackKey.parse("pack://mini/two"))
    private val transport = FakeTransport()
    private var creations = 0
    private val player =
        ClipPlayer {
            creations++
            transport
        }

    @Test
    fun closingWhileLoadingIsPublishedCannotStartTheReleasedTransport() {
        runBlocking {
            val closed =
                launch(Dispatchers.Unconfined) {
                    player.state.first { it.phase == ClipPhase.LOADING }
                    player.close()
                }
            player.play(first)
            closed.join()
        }
        assertEquals(1, transport.closes)
        assertEquals(0, transport.loads)
        assertEquals(ClipPhase.IDLE, player.state.value.phase)
    }

    @Test
    fun backgroundDuringPublicationDefersTheInitialLoadUntilAnExplicitPlay() {
        runBlocking {
            val paused =
                launch(Dispatchers.Unconfined) {
                    player.state.first { it.phase == ClipPhase.LOADING }
                    player.onBackground()
                }
            player.play(first)
            paused.join()
        }
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        assertEquals(0, transport.loads)
        player.play(first)
        assertEquals(1, transport.loads)
        assertEquals(0, transport.resumes)
    }

    @Test
    fun replayOfTheSameAssetDiscardsDelayedCallbacksFromTheOldLoad() {
        player.play(first)
        val ended = transport.event
        ended(ClipPhase.ENDED)
        player.play(first)
        transport.event(ClipPhase.PLAYING)
        for (late in listOf(ClipPhase.PAUSED, ClipPhase.ENDED, ClipPhase.ERROR)) ended(late)
        assertEquals(0, transport.pauses)
        assertEquals(ClipPhase.PLAYING, player.state.value.phase)
        transport.event(ClipPhase.PAUSED)
        assertEquals(1, transport.pauses)
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
    }

    @Test
    fun createsOnceAndRejectsLateEventsFromAReplacedClip() {
        assertEquals(ClipPhase.IDLE, player.state.value.phase)
        assertEquals(0, creations)
        player.play(first)
        assertEquals(ClipPhase.LOADING, player.state.value.phase)
        transport.event(ClipPhase.PLAYING)
        player.play(first)
        assertEquals(1, transport.loads)
        val stale = transport.event
        player.play(second)
        assertEquals(1, transport.stops)
        assertEquals(1, creations)
        stale(ClipPhase.ENDED)
        stale(ClipPhase.ERROR)
        assertEquals(second, player.state.value.clip)
        assertEquals(ClipPhase.LOADING, player.state.value.phase)
        transport.event(ClipPhase.PLAYING)
        assertEquals(ClipPhase.PLAYING, player.state.value.phase)
    }

    @Test
    fun replacementStopsAtTheOldRateAndStartsAtTheSelectedRate() {
        for (next in listOf(ClipSpeed.NORMAL, ClipSpeed.QUICK)) {
            player.play(first, ClipSpeed.DOUBLE)
            assertEquals(first to ClipSpeed.DOUBLE, transport.started)
            transport.event(ClipPhase.PLAYING)
            player.play(second, next)
            assertEquals(ClipSpeed.DOUBLE, transport.stoppedAt)
            assertEquals(second to next, transport.started)
            assertEquals(next, player.state.value.speed)
        }
        assertEquals(1, creations)
        assertEquals(4, transport.loads)
    }

    @Test
    fun explicitResumeAppliesItsRateBeforePlayingAndFocusRecoveryKeepsIt() {
        player.play(first, ClipSpeed.DOUBLE)
        player.pause()
        player.play(first, ClipSpeed.QUICK)
        assertEquals(ClipSpeed.QUICK, transport.resumedAt)
        player.onFocusLost()
        player.play(first)
        assertEquals(ClipSpeed.QUICK, transport.resumedAt)
        assertEquals(1, transport.loads)
        assertEquals(2, transport.resumes)
    }

    @Test
    fun replacingDuringASpeedChangeCannotRetuneTheNewSource() {
        player.play(first)
        runBlocking {
            val switched =
                launch(Dispatchers.Unconfined) {
                    player.state.first { it.speed == ClipSpeed.DOUBLE }
                    player.play(second, ClipSpeed.QUICK)
                }
            player.speed(ClipSpeed.DOUBLE)
            switched.join()
        }
        assertEquals(second to ClipSpeed.QUICK, transport.started)
        assertEquals(ClipSpeed.QUICK, transport.rate)
    }

    @Test
    fun pauseSeekSpeedEndAndExplicitRetry() {
        player.play(first)
        transport.event(ClipPhase.PLAYING)
        for (speed in ClipSpeed.entries) {
            player.speed(speed)
            assertEquals(speed, transport.rate)
            assertEquals(speed, player.state.value.speed)
        }
        player.pause()
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        player.seek(-1L)
        assertEquals(0L, player.positionMs)
        player.seek(40L)
        assertEquals(40L, player.positionMs)
        player.seek(Long.MAX_VALUE)
        assertEquals(1000L, player.positionMs)
        player.play(first)
        assertEquals(1, transport.resumes)
        transport.event(ClipPhase.ENDED)
        assertEquals(ClipPhase.ENDED, player.state.value.phase)
        player.play(first)
        transport.event(ClipPhase.ERROR)
        transport.event(ClipPhase.PLAYING)
        assertEquals(ClipPhase.ERROR, player.state.value.phase)
        assertEquals(2, transport.loads)
        player.play(first)
        assertEquals(3, transport.loads)
    }

    @Test
    fun seekingBackAfterEndStaysSilentUntilExplicitResume() {
        player.play(first, ClipSpeed.DOUBLE)
        transport.event(ClipPhase.PLAYING)
        player.seek(200L)
        assertEquals(true, transport.playWhenReadyAtSeek)

        transport.event(ClipPhase.ENDED)
        player.seek(400L)
        assertEquals(false, transport.playWhenReadyAtSeek)
        assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        assertEquals(400L, player.positionMs)
        player.play(first, ClipSpeed.QUICK)
        assertEquals(1, transport.loads)
        assertEquals(ClipSpeed.QUICK, transport.resumedAt)
    }

    @Test
    fun seekingAtOrBeyondTheEndCannotRearmAFinishedClip() {
        player.play(first)
        transport.event(ClipPhase.ENDED)
        player.seek(transport.durationMs)
        player.seek(Long.MAX_VALUE)
        assertEquals(null, transport.playWhenReadyAtSeek)
        assertEquals(ClipPhase.ENDED, player.state.value.phase)
        player.play(first, ClipSpeed.DOUBLE)
        assertEquals(2, transport.loads)
        assertEquals(first to ClipSpeed.DOUBLE, transport.started)
    }

    @Test
    fun interruptionsPauseEvenDuringLoadingAndCloseIsTerminal() {
        for (interrupt in listOf(player::onBackground, player::onFocusLost, player::onHeadphonesUnplugged)) {
            player.play(first)
            val before = transport.pauses
            interrupt()
            assertEquals(before + 1, transport.pauses)
            transport.event(ClipPhase.PLAYING)
            assertEquals(ClipPhase.PAUSED, player.state.value.phase)
        }
        player.close()
        player.close()
        transport.event(ClipPhase.PLAYING)
        player.play(second)
        assertEquals(1, transport.closes)
        assertEquals(ClipPhase.IDLE, player.state.value.phase)
    }

    private class FakeTransport : ClipTransport {
        override var positionMs = 0L
        override val durationMs = 1000L
        var event: (ClipPhase) -> Unit = { error("No active load") }
        var rate = ClipSpeed.NORMAL
        var started: Pair<PackKey, ClipSpeed>? = null
        var stoppedAt: ClipSpeed? = null
        var resumedAt: ClipSpeed? = null
        private var playWhenReady = false
        var playWhenReadyAtSeek: Boolean? = null
        var loads = 0
        var stops = 0
        var pauses = 0
        var resumes = 0
        var closes = 0

        override fun load(
            clip: PackKey,
            onPhase: (ClipPhase) -> Unit,
        ) {
            started = clip to rate
            playWhenReady = true
            loads++
            event = onPhase
        }

        override fun resume() {
            playWhenReady = true
            resumedAt = rate
            resumes++
        }

        override fun pause() {
            playWhenReady = false
            pauses++
        }

        override fun stop() {
            stoppedAt = rate
            stops++
        }

        override fun seek(positionMs: Long) {
            playWhenReadyAtSeek = playWhenReady
            this.positionMs = positionMs
        }

        override fun speed(value: ClipSpeed) {
            rate = value
        }

        override fun close() {
            closes++
        }
    }
}
