package studio.media.bench

import studio.kernel.AssetId
import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class BenchPairTest {
    /** A real tape, and a loudspeaker that is four pieces behind. */
    private class FakePair(
        rooms: List<LayerPcm>,
    ) : PairTransport {
        private val tape = PairTape(rooms)
        private val out = ByteBuffer.allocateDirect(HOP * 4).order(ByteOrder.nativeOrder())
        private var written = 0L
        var gain = 0f
        var closes = 0
        lateinit var hear: (Int?) -> Unit
        lateinit var fail: () -> Unit

        override fun start(
            onHeard: (Int?) -> Unit,
            onFail: () -> Unit,
        ) {
            hear = onHeard
            fail = onFail
        }

        override fun order(next: PairOrder) {
            tape.order = next
        }

        override fun volume(gain: Float) {
            this.gain = gain
        }

        override fun close() {
            closes++
        }

        /** The last sound of each 20 ms. */
        fun run(ms: Int): List<Int> =
            List(ms / 20) {
                out.clear()
                val sounds = closes == 0 && tape.fill(out) == TapeStep.SOUND
                if (sounds) written += HOP
                if (closes == 0) hear(tape.heard(written - (if (sounds) 4 * HOP else 1)))
                if (sounds) (out.getShort((HOP - 1) * 4) * gain).toInt() else 0
            }
    }

    private val slot = FakeSlot()
    private var leases = 0
    private val made = mutableListOf<FakePair>()
    private val pair =
        BenchPair({ silence, volume -> slot.lease(silence, volume).also { leases++ } }) { here, other ->
            FakePair(listOf(1_000, 5_000).map { first -> pcm(9_000, 1) { frame, _ -> first + frame / HOP } }).also {
                assertEquals(listOf("here", "other"), listOf(here, other).map { sound -> sound.file.value })
                made += it
            }
        }
    private val last get() = made.last()

    private fun sound(
        name: String,
        room: BenchSide? = BenchSide.MIDDLE,
    ) = BenchSound(AssetId(name), 9_000, listOf(BenchSide.LEFT, BenchSide.RIGHT, room, null, null))

    private fun open() = pair.open(sound("here"), 1_000, sound("other"), 3_000)

    @Test
    fun theyTakeTurnsBehindOneSlotUntilItIsStopped() {
        open()
        assertEquals(listOf(0, null), listOf(last.run(100).max(), pair.heard.value), "Nothing sounds by itself")
        pair.play()
        assertTrue(!slot.free)
        for (turn in 0..5) {
            assertEquals(if (turn % 2 == 0) 1_051 else 5_151, last.run(2_000)[1])
            assertEquals(turn % 2, pair.heard.value)
            pair.play()
        }
        assertEquals(1, leases, "The second does not silence the first")
        pair.stop()
        assertNull(pair.heard.value, "At once")
        last.run(20)
        assertNull(pair.heard.value, "Nor while the last of it is on its way")
        assertEquals(0, last.run(400).max())
        pair.play()
        assertEquals(1_050, last.run(200).first(), "It begins again with this recording")
        assertEquals(0 to 1, pair.heard.value to leases)
        pair.close()
        assertTrue(slot.free && last.closes == 1 && pair.heard.value == null)
    }

    @Test
    fun whenAVoiceWouldBeHeardAgainTheSilentTurnsStopAndTheNextPressSounds() {
        open()
        slot.allowed = false
        pair.play()
        last.run(100)
        assertEquals(true to 0, pair.mute.value to pair.heard.value)
        slot.allowed = true
        pair.regained()
        assertEquals(false to null, pair.mute.value to pair.heard.value)
        assertEquals(0, last.run(400).max())
        pair.play()
        assertTrue(last.run(100).max() > 0)
        pair.regained()
        assertTrue(last.run(100).max() > 0, "who is heard goes on")
    }

    @Test
    fun aFingerTakesTheSoundAlongAndTheTurnStaysAsLongAsItIs() {
        open()
        pair.play()
        last.run(1_000)
        pair.move(2_000, 4_000)
        assertEquals((1_150 until 1_200).toList(), last.run(1_000))
        assertEquals((5_200 until 5_300).toList(), last.run(2_000))
        pair.stop()
        last.run(400)
        pair.move(0, 0)
        assertEquals(0, last.run(400).max(), "A finger alone starts nothing")
    }

    @Test
    fun whateverTakesTheSlotStopsBoth() {
        open()
        pair.play()
        last.run(2_200)
        slot.allowed = false
        slot.end()
        assertNull(pair.heard.value)
        assertEquals(0f, last.gain, "At once, not after the buffer")
        last.run(400)
        pair.play()
        assertEquals(0, last.run(2_200).max(), "Silent during the call")
        assertEquals(1, pair.heard.value, "The picture shows the turns all the same")
        assertTrue(pair.mute.value, "and says that nobody can hear them")
        pair.rest()
        slot.allowed = true
        pair.play()
        assertEquals(1_051, last.run(200)[1])
    }

    @Test
    fun whatCannotBeDecodedOrHasNoRoomIsNeverHeard() {
        open()
        pair.play()
        last.run(200)
        val broken = last
        broken.fail()
        assertTrue(slot.free && broken.closes == 1 && pair.broken.value)
        pair.play()
        pair.move(0, 0)
        broken.hear(1)
        assertNull(pair.heard.value)
        assertTrue(slot.free, "What cannot sound does not take the slot")
        pair.open(sound("here"), 0, sound("other", room = null), 0)
        pair.play()
        assertEquals(listOf(broken), made)
        open()
        assertFalse(pair.broken.value, "Other files, another try")
        pair.play()
        broken.fail()
        last.run(200)
        assertFalse(pair.broken.value)
        assertEquals(0, pair.heard.value, "An old fault does not stop a new pair")
    }
}
