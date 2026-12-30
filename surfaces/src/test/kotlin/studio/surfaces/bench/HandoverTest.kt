package studio.surfaces.bench

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.bench.Bench
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The second after the pull, frame by frame: what the ear has, and at which place of the recording. */
@Suppress("MagicNumber")
internal class HandoverTest {
    @Test
    fun theLayersTakeOverInTheSamePlaceOnEveryPhoneAndAtEveryPace() {
        for (rate in listOf(1f, 1.5f, 2f)) {
            for (lag in listOf(40L, 110L, 150L, 260L, 420L)) {
                val name = "rate $rate, $lag ms to the ear"
                val room = Room(lag, rate)
                val at = assertNotNull(room.untilTaken(), name)
                assertTrue(at < 2_500, "$name: after $at ms")
                assertTrue(abs(room.jump) <= 25, "$name: jumps ${room.jump} ms")
                assertEquals(1, room.voices, name)
                assertEquals(BenchRun.RUNS, room.sound.now)
            }
        }
    }

    @Test
    fun aDecoderThatIsStillFarBehindIsWaitedForWhileTheNoteGoesOn() {
        val room = Room(lag = 120, decodes = 20)
        val at = assertNotNull(room.untilTaken(limit = 60_000))
        assertTrue(at in 15_000L..17_500L, "300 s need 15 s: after $at ms")
        assertTrue(abs(room.jump) <= 25, "${room.jump}")
        assertEquals(1, room.voices)
    }

    @Test
    fun aFingerOrAKeyDoesNotWait() {
        Room(lag = 120, decodes = 1).run {
            sound.under(200_000)
            assertEquals(
                listOf(1, 1),
                listOf(voices, layers.unders),
                "the layers are heard under the finger, the note is not",
            )
            assertFalse(slot.status.value.playing)
        }
        Room(lag = 120, decodes = 1).run {
            advance(1_600)
            sound.pause()
            assertEquals(0 to BenchRun.RESTS, voices to sound.now)
            assertEquals(START_MS + 1_600, sound.placeMs, "it stands where the ear was")
            advance(1_600)
            assertEquals(0 to START_MS + 1_600, voices to sound.placeMs)
        }
    }

    @Test
    fun aNoteThatStopsByItselfAndASoundThatBreaksLeaveSilenceInTheSamePlace() {
        Room(lag = 120, decodes = 1).run {
            advance(500)
            slot.status.value = slot.status.value.copy(playing = false)
            advance(100)
            assertEquals(0 to BenchRun.RESTS, voices to sound.now)
            assertTrue(abs(sound.placeMs - START_MS - 500) < 40, "${sound.placeMs}")
        }
        Room(lag = 120, decodes = 1).run {
            advance(500)
            layers.run.value = BenchRun.BROKEN
            advance(100)
            assertEquals(0 to BenchRun.BROKEN, voices to sound.now)
        }
    }

    /** One second of a phone: a note in its chat, layers that need [lag] to the ear, and a decoder [decodes] times as fast. */
    private class Room(
        private val lag: Long,
        rate: Float = 1f,
        private val decodes: Long = 1_000_000,
    ) {
        private var time = 0L
        val slot = FakeSlot(rate) { time }
        val layers = Layers()
        private val note = PlayingNote(target, slot, slot.status.value)
        val sound = Handover(note, layers)
        private val frames = BroadcastFrameClock()
        private val scope = CoroutineScope(Dispatchers.Unconfined + frames)
        var jump = 0L
        val voices: Int get() = listOf(slot.status.value.playing, layers.readAloud()).count { it }

        init {
            scope.launch { note.watch() }
            scope.launch { sound.meet() }
        }

        fun advance(ms: Long) = repeat((ms / FRAME).toInt()) { frame() }

        private fun frame() {
            time += FRAME
            frames.sendFrame(time * 1_000_000)
        }

        /** The time at which the layers have it. Until then there is one voice, and it is the note. */
        fun untilTaken(limit: Long = 5_000): Long? {
            while (time < limit) {
                assertEquals(1, voices, "at $time ms")
                val before = slot.positionMs(target)
                frame()
                if (layers.loud) {
                    return time.also {
                        jump =
                            layers.placeMs - before - (FRAME * slot.status.value.rate).toLong()
                    }
                }
            }
            return null.also { scope.cancel() }
        }

        inner class Layers : BenchAudio {
            private var from = 0L
            private var asked = 0L
            var loud = false
            var unders = 0
            override val run = MutableStateFlow(BenchRun.RESTS)
            override val now get() = run.value
            override val mute = MutableStateFlow(false)
            private var stood = 0L
            private var runs = false

            /** A place sounds after the way to the ear, and not before it is decoded. */
            private val begins get() = maxOf(asked, from / decodes) + lag
            override val placeMs get() = if (runs) from + (time - begins).coerceAtLeast(0) else stood

            fun heard() = loud && (unders > 0 || (runs && time >= begins))

            override fun shadow(atMs: Long) {
                from = atMs
                asked = time
                runs = true
            }

            override fun play() {
                loud = true
                slot.status.value = slot.status.value.copy(playing = false)
                run.value = BenchRun.RUNS
            }

            override fun pause() {
                stood = placeMs
                runs = false
                loud = false
                if (now != BenchRun.BROKEN) run.value = BenchRun.RESTS
            }

            override fun seek(toMs: Long) {
                stood = toMs
                from = toMs
                asked = time
            }

            override fun round(span: LongRange?) = Unit

            override fun under(atMs: Long) {
                unders++
            }

            override fun off() = Unit

            override fun hear(mix: Bench.Mix) = Unit

            override fun close() = Unit
        }
    }

    internal class FakeSlot(
        rate: Float,
        private val time: () -> Long,
    ) : AudioSlot {
        val status = MutableStateFlow(VoicePlayback(selected = true, playing = true, rate = rate))
        private var stood = START_MS

        override fun updates(target: VoiceTarget) = status

        override fun positionMs(target: VoiceTarget): Long =
            if (status.value.playing) (START_MS + time() * status.value.rate).toLong().also { stood = it } else stood

        override fun toggle(
            target: VoiceTarget,
            rate: Float,
        ) {
            status.value = status.value.copy(playing = !status.value.playing)
        }

        override fun seek(
            target: VoiceTarget,
            positionMs: Long,
        ) = Unit

        override fun speed(
            target: VoiceTarget,
            rate: Float,
        ) = Unit
    }

    private companion object {
        const val START_MS = 300_000L
        const val FRAME = 16L
        val target =
            VoiceTarget(
                ThreadId("chat"),
                Item.Bubble(1, null, ContactId("one"), Body.Media("voice")),
                AssetRef("note", "voice", false),
            )
    }
}
