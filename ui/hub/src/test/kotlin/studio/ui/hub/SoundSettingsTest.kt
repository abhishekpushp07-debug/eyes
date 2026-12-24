package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.hub.settings.SoundChannel
import studio.ui.hub.settings.changedVolume
import studio.ui.hub.settings.gainsSince

@Suppress("MagicNumber") // Fixed exact slider fractions.
internal class SoundSettingsTest {
    @Test
    fun aSliderRoutesJustOneGainAndMasterPreservesVibration() {
        val before = HubSettings(lightHaptics = true)
        val calls = mutableListOf<Pair<SoundChannel, Float>>()
        val adjusted = before.changedVolume(SoundChannel.VOICES, 0.6f)
        adjusted.gainsSince(before) { bus, value -> calls += bus to value }
        assertEquals(listOf(SoundChannel.VOICES to 0.6f), calls)
        val off = adjusted.copy(soundEnabled = false)
        calls.clear()
        off.gainsSince(adjusted) { bus, value -> calls += bus to value }
        assertEquals(SoundChannel.entries.map { it to 0f }, calls)
        assertTrue(off.haptics && off.lightHaptics)
        calls.clear()
        adjusted.gainsSince(off) { bus, value -> calls += bus to value }
        assertEquals(0.6f, calls.toMap()[SoundChannel.VOICES])
    }
}
