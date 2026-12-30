package studio.media.bench

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.kernel.AssetId
import studio.media.audio.ClipPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The plug is back. One press must be enough, and nothing may burst into a quiet room before it. */
@Suppress("MagicNumber")
class HeardAgainTest {
    private val slot = FakeSlot()
    private lateinit var tape: FakeTransport
    private val player =
        BenchPlayer(slot::lease) { sound ->
            FakeTransport(pcm(10_000, 1) { _, _ -> 1_000 }, sound.sides.filterNotNull()).also { tape = it }
        }

    private fun sounds() = tape.run(200).any { it != 0 }

    private fun silent() {
        player.open(BenchSound(AssetId("layers"), 10_000, listOf(BenchSide.MIDDLE)))
        slot.allowed = false
        player.play()
        assertEquals(ClipPhase.PLAYING to true, player.state.value.run { phase to mute })
    }

    @Test
    fun theSilentStripStopsAndTheNextPressSounds() {
        silent()
        slot.allowed = true
        player.regained()
        assertEquals(ClipPhase.PAUSED to false, player.state.value.run { phase to mute })
        tape.run(200)
        val stands = player.positionMs
        assertFalse(sounds())
        assertEquals(stands, player.positionMs, "It must not run on unseen, or Play would begin somewhere else")
        player.play()
        assertTrue(sounds())
        player.regained()
        assertEquals(ClipPhase.PLAYING, player.state.value.phase)
        assertTrue(sounds(), "Whoever is heard goes on")
    }

    @Test
    fun aFingerOnTheStripIsLeftAlone() {
        silent()
        player.drag(5_000)
        player.regained()
        assertTrue(player.state.value.mute)
        assertEquals(5_000L, player.positionMs)
        player.drop()
        player.regained()
        assertFalse(player.state.value.mute)
        assertEquals(5_000L, player.positionMs)
    }

    @Test
    fun itIsTriedForAsLongAsNobodyHearsAndNoLonger() =
        runBlocking {
            val mute = MutableStateFlow(false)
            var tried = 0
            val asks = launch { heardAgain(mute) { if (++tried == 2) mute.value = false } }
            delay(600)
            assertEquals(0, tried)
            mute.value = true
            delay(1_700)
            asks.cancel()
            assertEquals(2, tried)
        }
}
