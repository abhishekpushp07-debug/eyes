package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.AudioEngine
import studio.media.audio.AudioMixer
import studio.media.audio.Bus
import studio.media.audio.SILENT
import studio.media.audio.UNITY
import studio.platform.Settings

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
        sink.writes.clear()
        now += MIDDLE
        mixer.tick()
        assertEquals(HALF * MID_GAIN, sink.gains[Bus.CLIP])
        now += MIDDLE
        mixer.tick()
        assertEquals(HALF, sink.gains[Bus.CLIP])
        mixer.tick()
        assertEquals(listOf(Bus.CLIP to HALF * MID_GAIN, Bus.CLIP to HALF), sink.writes)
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

    @Test
    fun changingVoicesSendsOneGainAndMasterMutesThenRestoresEveryBus() {
        val initial = Settings(lightHaptics = true)
        mixer.applyVolumes(initial)
        assertTrue(mixer.prepareClip())
        sink.writes.clear()
        val voice = initial.copy(voiceVolume = HALF)
        mixer.applyVolumes(voice)
        now += END
        mixer.tick()
        mixer.tick()
        assertEquals(listOf(Bus.CLIP to HALF), sink.writes)
        val atmosphere = voice.copy(ambienceVolume = MID_GAIN)
        sink.writes.clear()
        mixer.applyVolumes(atmosphere)
        now += END
        mixer.tick()
        assertEquals(mapOf(Bus.AMBIENT to MID_GAIN, Bus.TENSION to MID_GAIN), sink.writes.toMap())
        val saved = sink.gains.toMap()
        mixer.applyVolumes(atmosphere.copy(soundEnabled = false))
        now += END
        mixer.tick()
        assertEquals(Bus.entries.associateWith { SILENT }, sink.gains)
        mixer.applyVolumes(atmosphere)
        now += END
        mixer.tick()
        assertEquals(saved, sink.gains)
    }

    private class FakeSink : AudioEngine {
        val writes = mutableListOf<Pair<Bus, Float>>()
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
            writes.add(bus to gain)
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
