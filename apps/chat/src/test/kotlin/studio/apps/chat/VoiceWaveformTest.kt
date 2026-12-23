package studio.apps.chat

import studio.apps.chat.media.VoiceBars
import studio.apps.chat.media.VoiceWaveform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class VoiceWaveformTest {
    @Test
    fun fallbackIsStableAndUsesBothInputs() {
        val first = VoiceWaveform.bars("one", DURATION, null)
        assertEquals(VoiceBars.BARS, first.size)
        assertEquals(first, VoiceWaveform.bars("one", DURATION, emptyList()))
        assertEquals(first, VoiceWaveform.bars("one", DURATION, null))
        assertNotEquals(first, VoiceWaveform.bars("two", DURATION, null))
        assertNotEquals(first, VoiceWaveform.bars("one", OTHER_DURATION, null))
    }

    @Test
    fun validMeasurementsAlwaysWin() {
        val measured = List(VoiceBars.PEAKS) { VoiceBars.MAX }
        assertEquals(List(VoiceBars.BARS) { FULL }, VoiceWaveform.bars("sample", DURATION, measured))
    }

    private companion object {
        const val DURATION = 1000L
        const val OTHER_DURATION = 1001L
        const val FULL = 1f
    }
}
