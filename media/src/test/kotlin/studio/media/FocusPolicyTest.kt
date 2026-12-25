package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.Bus
import studio.media.audio.FocusChange
import studio.media.audio.FocusPolicy
import studio.media.audio.Transport
import studio.media.audio.UNITY

internal class FocusPolicyTest {
    private val policy = FocusPolicy()

    @Test
    fun voiceDucksOnlySustainedLayers() {
        policy.speaking(true)
        assertEquals(UNITY, policy.plan(Bus.UI).gain)
        assertEquals(UNITY, policy.plan(Bus.CLIP).gain)
        assertEquals(DUCK, policy.plan(Bus.AMBIENT).gain)
        assertEquals(DUCK, policy.plan(Bus.TENSION).gain)
        policy.speaking(false)
        assertEquals(DUCK_MS, policy.plan(Bus.AMBIENT).rampMs)
        assertEquals(UNITY, policy.plan(Bus.TENSION).gain)
    }

    @Test
    fun focusGainCannotResumeInBackgroundOrAfterPermanentLoss() {
        policy.focus(FocusChange.TRANSIENT_LOSS)
        assertAll(Transport.PAUSE)
        policy.focus(FocusChange.GAIN)
        assertAll(Transport.PLAY)
        assertEquals(RESUME_MS, policy.plan(Bus.UI).rampMs)
        policy.foreground(false)
        policy.focus(FocusChange.GAIN)
        assertAll(Transport.PAUSE)
        policy.focus(FocusChange.PERMANENT_LOSS)
        policy.focus(FocusChange.GAIN)
        assertAll(Transport.STOP)
        policy.foreground(true)
        assertAll(Transport.PLAY)
    }

    @Test
    fun backgroundAbandonsTransientLossEvenWhenNoGainArrives() {
        policy.focus(FocusChange.TRANSIENT_LOSS)
        policy.foreground(false)
        assertAll(Transport.PAUSE)
        policy.foreground(true)
        assertAll(Transport.PLAY)
    }

    @Test
    fun unplugAlwaysPausesSpeech() {
        policy.unplug(false)
        assertAll(Transport.PAUSE)
        policy.headphonesConnected()
        policy.speaking(true)
        policy.unplug(true)
        assertEquals(Transport.PAUSE, policy.plan(Bus.CLIP).transport)
        assertEquals(Transport.PLAY, policy.plan(Bus.AMBIENT).transport)
        assertEquals(UNITY, policy.plan(Bus.AMBIENT).gain)
    }

    @Test
    fun stalePlaybackEventsCannotUndoHeadphoneInterruptions() {
        policy.speaking(true)
        policy.unplug(false)
        assertFalse(policy.resumeClip())
        policy.headphonesConnected()
        policy.speaking(true)
        assertEquals(Transport.PAUSE, policy.plan(Bus.CLIP).transport)
        policy.unplug(true)
        policy.speaking(true)
        assertEquals(Transport.PAUSE, policy.plan(Bus.CLIP).transport)
        assertEquals(UNITY, policy.plan(Bus.TENSION).gain)
        assertTrue(policy.resumeClip())
        policy.speaking(true)
        assertEquals(Transport.PLAY, policy.plan(Bus.CLIP).transport)
        assertEquals(DUCK, policy.plan(Bus.AMBIENT).gain)
    }

    private fun assertAll(expected: Transport) {
        assertTrue(Bus.entries.all { policy.plan(it).transport == expected })
    }

    private companion object {
        const val DUCK = 0.25118864f
        const val DUCK_MS = 200
        const val RESUME_MS = 300
    }
}
