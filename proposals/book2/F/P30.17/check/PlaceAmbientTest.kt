package check

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.kernel.PlaceId
import studio.media.FakeRoomAudio
import studio.media.audio.AudioEngine
import studio.media.audio.AudioMixer
import studio.media.audio.Bus
import studio.media.audio.MIX_RAMP_MS
import studio.media.bed.PlaceBeds
import studio.platform.Settings
import studio.script.model.PlaceDef
import studio.script.model.SpotDef

class PlaceAmbientTest {
    @Test fun volumeChangesCannotBypassTheAwayStepEvenWhenTheTargetStaysTheSame() {
        val audio = FakeRoomAudio()
        val sink = object : AudioEngine by audio {
            var ambient = Float.NaN
            override fun setBusGain(bus: Bus, gain: Float) {
                // The mixer updates the sink's volume before resuming its playback.
                if (bus == Bus.AMBIENT) ambient = gain
            }
        }
        var now = 0L
        val mixer = AudioMixer({ now }) { sink }
        val base = PlaceBeds.Mix("street", 0.4f, 0f)
        mixer.applyVolumes(Settings(ambienceVolume = base.ambientGain))
        mixer.bed(base.bed, 0)
        val beds = PlaceBeds(mixer, 600, base)

        fun away(volume: Float) {
            mixer.applyVolumes(Settings(ambienceVolume = volume))
            beds.update(base.copy(ambientGain = volume), "hall", true)
        }
        fun afterRamp(expected: Float) {
            now += MIX_RAMP_MS
            mixer.tick()
            assertEquals(expected, sink.ambient)
        }

        away(0.8f)
        afterRamp(0.4f)
        for (volume in listOf(0.8f, 0.5f)) {
            beds.setPaused(true)
            mixer.pauseAll()
            away(0.6f)
            away(volume)
            now += MIX_RAMP_MS
            mixer.resumeAll()
            assertEquals(volume / 2, sink.ambient)
            beds.setPaused(false)
            afterRamp(volume / 2)
        }
        beds.update(base.copy(ambientGain = 0.5f), null, false)
        afterRamp(0.5f)
        assertEquals(listOf("street", "hall", "street"), audio.changes.map { it.first })
        mixer.release()
        assertEquals(0, audio.allocated)
    }

    @Test fun everySpotUsesThePlaceAmbientId() {
        val hall = PlaceDef(
            PlaceId("hall"), "Hall", ambient = "room",
            spots = listOf(SpotDef("east", "E"), SpotDef("west", "W")),
        )
        val audio = FakeRoomAudio()
        val base = PlaceBeds.Mix(null, 1f, 0f)
        val beds = PlaceBeds(audio, 480, base)
        repeat(hall.spots.size) { beds.update(base, hall.ambient, false) }
        beds.update(base, null, false)
        assertEquals(listOf("room" to 480, null to 480), audio.changes)
    }
}
