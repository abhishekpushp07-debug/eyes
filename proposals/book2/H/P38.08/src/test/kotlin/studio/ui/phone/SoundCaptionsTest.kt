package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.platform.a11y.CaptionPreference
import studio.ui.phone.speech.SoundCaptions
import studio.ui.phone.speech.SoundCaptions.Setting
import studio.ui.phone.speech.SoundCaptions.Slot
import studio.ui.phone.speech.SoundCaptions.Surface

class SoundCaptionsTest {
    private var systemOn = true
    private val captions = SoundCaptions(CaptionPreference { systemOn })

    @Test fun transcriptStartsWithDescriptionAndSceneBedAppearsOnce() {
        val transcript = mutableListOf("L0", "L1")
        val note = checkNotNull(captions.start(0, Surface.VOICE_NOTE, "S0", 3))
        assertEquals(Slot.TRANSCRIPT_TOP, note.slot)
        note.insertInto(transcript)
        assertEquals(listOf("[S0]", "L0", "L1"), transcript)

        val scene = mutableListOf("L2")
        val spoken = mutableListOf<String>()
        repeat(3) {
            captions.start(1, Surface.SCENE, "S1", 3)?.let {
                assertEquals(Slot.CAPTION_LIST, it.slot)
                it.insertInto(scene)
                spoken.add(it.text)
            }
        }
        assertEquals(listOf("L2", "[S1]"), scene)
        assertEquals(listOf("[S1]"), spoken)
    }

    @Test fun positiveVolumeFollowsSystemButZeroForcesBothSurfaces() {
        systemOn = false
        assertNull(captions.start(1, Surface.VOICE_NOTE, "S0", 1))
        assertNull(captions.start(2, Surface.SCENE, "S1", 1))
        assertEquals("[S0]", captions.start(3, Surface.VOICE_NOTE, "S0", 0)?.text)
        assertEquals("[S1]", captions.start(4, Surface.SCENE, "S1", 0)?.text)
    }

    @Test fun settingOverridesSystemAndMuteOverridesSettingWithoutConsultingSystem() {
        val explicit = SoundCaptions { error("unexpected platform query") }
        assertEquals("[S]", explicit.start(1, Surface.CALL, "S", 1, Setting.ON)?.text)
        assertNull(explicit.start(2, Surface.CALL, "S", 1, Setting.OFF))
        assertEquals("[S]", explicit.start(3, Surface.CALL, "S", 0, Setting.OFF)?.text)
        assertEquals("[S]", explicit.start(4, Surface.CALL, "S", 0)?.text)
    }

    @Test fun settingsApplyAtStartAndEarlierEventsStayRetired() {
        systemOn = false
        assertNull(captions.start(1, Surface.SCENE, "S", 1))
        systemOn = true
        assertNull(captions.start(1, Surface.SCENE, "S", 0))
        assertEquals("[S]", captions.start(2, Surface.SCENE, "S", 1)?.text)
        assertEquals("[S]", captions.start(3, Surface.SCENE, "S", 1)?.text)
        assertNull(captions.start(2, Surface.SCENE, "S", 1))
    }

    @Test fun recordingAndCallAppendAtBedStartAndStreamUsesItsOwnSlot() {
        for ((index, surface) in listOf(Surface.RECORDING, Surface.CALL).withIndex()) {
            val rows = mutableListOf("L0")
            val line = checkNotNull(captions.start(index.toLong(), surface, "S", 1))
            assertEquals(Slot.CAPTION_LIST, line.slot)
            line.insertInto(rows)
            assertEquals(listOf("L0", "[S]"), rows)
        }
        assertEquals(Slot.BELOW_STREAM, captions.start(2, Surface.STREAM, "S", 1)?.slot)
    }

    @Test fun noDecisionOrAtmosphereEmitsNothingEvenAtZeroVolume() {
        for ((index, decision) in listOf(null, "", "  ", "atmosphere").withIndex()) {
            assertNull(captions.start(index.toLong(), Surface.RECORDING, decision, 0))
        }
        assertEquals("[ S0 · S1 ]", SoundCaptions.bracket(" S0 · S1 "))
    }
}
