package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.AudioEngine
import studio.media.audio.AudioMixer
import studio.media.audio.Bus
import studio.media.audio.SILENT
import studio.media.audio.UNITY

internal class AudioEngineTest {
    private var now = START
    private val sink = FakeSink()
    private var creations = NONE
    private val mixer =
        AudioMixer({ now }) {
            creations++
            sink
        }

    @Test
    fun rampsMultiplyAndRetargetWithoutAStep() {
        assertEquals(NONE, creations)
        mixer.cue("a")
        mixer.setMasterGain(HALF)
        mixer.setBusGain(Bus.UI, HALF)
        assertEquals(UNITY, sink.gains[Bus.UI])
        now = MIDDLE
        mixer.tick()
        assertEquals(MID_GAIN * MID_GAIN, sink.gains[Bus.UI])
        now = END
        mixer.tick()
        assertEquals(HALF * HALF, sink.gains[Bus.UI])
        assertEquals(HALF, sink.gains[Bus.CLIP])
        mixer.setBusGain(Bus.CLIP, SILENT)
        now += MIDDLE
        mixer.setBusGain(Bus.CLIP, UNITY)
        mixer.tick()
        assertEquals(HALF * HALF, sink.gains[Bus.CLIP])
    }

    @Test
    fun silenceDoesNotAllocateAndReleaseIsTerminal() {
        mixer.bed(null)
        mixer.tension(SILENT)
        mixer.pauseAll()
        mixer.cue("drop")
        assertEquals(NONE, creations)
        mixer.resumeAll()
        mixer.bed("room")
        mixer.cue("play")
        mixer.release()
        mixer.release()
        mixer.cue("ignore")
        assertEquals(ONCE, creations)
        assertEquals(ONCE, sink.releases)
        assertEquals(listOf("play"), sink.cues)
        assertTrue(sink.gains.keys.containsAll(Bus.entries))
    }

    @Test
    fun restoredMuteAndBusLevelsApplyBeforeTheFirstSound() {
        mixer.setMasterGain(SILENT)
        mixer.cue("muted")
        mixer.setMasterGain(HALF)
        mixer.setBusGain(Bus.UI, SILENT)
        mixer.cue("still muted")
        assertEquals(NONE, creations)
        mixer.setBusGain(Bus.CLIP, HALF)
        mixer.bed("room")
        assertEquals(SILENT, sink.gains[Bus.UI])
        assertEquals(HALF * HALF, sink.gains[Bus.CLIP])
        assertTrue(sink.cues.isEmpty())
    }

    private class FakeSink : AudioEngine {
        val cues = mutableListOf<String>()
        val gains = mutableMapOf<Bus, Float>()
        var releases = NONE

        override fun cue(
            id: String,
            gain: Float,
        ) {
            cues.add(id)
        }

        override fun bed(
            id: String?,
            fadeMs: Int,
        ) = Unit

        override fun tension(level: Float) = Unit

        override fun setBusGain(
            bus: Bus,
            gain: Float,
        ) {
            gains[bus] = gain
        }

        override fun pauseAll() = Unit

        override fun resumeAll() = Unit

        override fun release() {
            releases++
        }
    }

    private companion object {
        const val NONE = 0
        const val ONCE = 1
        const val START = 0L
        const val MIDDLE = 60L
        const val END = 120L
        const val HALF = 0.5f
        const val MID_GAIN = 0.75f
    }
}
