package studio.apps.chat

import studio.apps.chat.media.VoiceWaveform
import studio.apps.chat.media.voiceBars
import studio.script.model.ir.AssetRef
import studio.script.model.ir.VoicePeaks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One second of peaks at full scale.
class PackedWaveformTest {
    @Test
    fun usesActualPeaksForVoiceOnlyOtherwiseUsesTheStatedDurationSeed() {
        val waveform = VoicePeaks(1000L, List(64) { 255 })
        val voice = AssetRef("sample", "voice", false, hash = "present", waveform = waveform)
        assertEquals(40, voice.voiceBars(1000L).size)
        assertTrue(voice.voiceBars(1000L).all { it == 1f })
        val fallback = VoiceWaveform.bars("sample", 1000L, null)
        assertEquals(fallback, voice.copy(placeholder = true, hash = null).voiceBars(1000L))
        assertEquals(fallback, voice.copy(kind = "image").voiceBars(1000L))
        assertEquals(fallback, voice.copy(waveform = null).voiceBars(1000L))
        assertEquals(fallback, voice.copy(waveform = VoicePeaks(1000L, listOf(17))).voiceBars(1000L))
    }
}
