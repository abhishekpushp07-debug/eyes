package studio.media

import kotlinx.coroutines.flow.MutableStateFlow
import studio.media.audio.AudioSlot
import studio.media.audio.Bus
import studio.media.audio.ClipPhase
import studio.media.audio.ClipSpeed
import studio.media.audio.ClipState
import studio.media.audio.FocusChange
import studio.media.audio.FocusPolicy
import studio.media.audio.VoiceBus
import studio.media.image.PackKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class VoiceBusTest {
    private val clip = checkNotNull(PackKey.parse("pack://mini/one"))
    private var granted = true
    private var now = START
    private var gain = FULL
    private val policy = FocusPolicy()
    private val bus = VoiceBus(policy, { now }, { granted })
    private val slot = Voice()

    @Test
    fun firstOutputUsesThePersistedLevelAndWaitsForAudioFocus() {
        bus.volume(HALF)
        bus.attach(slot) { gain = it }
        assertEquals(HALF, gain)
        granted = false
        assertFalse(bus.prepare(slot))
        granted = true
        assertTrue(bus.prepare(slot))
        slot.play(clip)
        assertTrue(bus.inUse)
        bus.disconnect()
        assertFalse(bus.inUse)
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
    }

    @Test
    fun transientLossRestartsOnlyThisSelectionThroughTheFocusRamp() {
        interrupt()
        assertTrue(bus.inUse)
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
        policy.focus(FocusChange.GAIN)
        bus.regain()
        assertEquals(ClipPhase.PLAYING, slot.state.value.phase)
        assertEquals(ZERO, gain)
        now = policy.plan(Bus.CLIP).rampMs.toLong() / TWO
        bus.tick()
        assertEquals(HALF, gain)
        now *= TWO
        bus.tick()
        assertEquals(FULL, gain)
        bus.regain()
        assertEquals(TWO, slot.starts)
    }

    @Test
    fun cancelledInterruptedClipStaysPausedOnFocusGain() {
        interrupt()
        bus.cancel()
        policy.focus(FocusChange.GAIN)
        bus.regain()
        assertFalse(bus.inUse)
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
    }

    @Test
    fun replacingASelectionOrLosingHeadphonesCannotRestartSpeech() {
        interrupt()
        val next = Voice()
        bus.attach(next) { gain = it }
        policy.focus(FocusChange.GAIN)
        bus.regain()
        assertFalse(bus.prepare(slot))
        assertEquals(ClipPhase.IDLE, next.state.value.phase)
        policy.unplug(false)
        assertFalse(bus.prepare(next))
        policy.headphonesConnected()
        assertFalse(bus.inUse)
        assertTrue(bus.prepare(next))
    }

    @Test
    fun evenARefusedNewSelectionCancelsTheInterruptedOne() {
        interrupt()
        assertFalse(bus.prepare(slot))
        policy.focus(FocusChange.GAIN)
        bus.regain()
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
        assertFalse(bus.inUse)
    }

    private fun interrupt() {
        bus.attach(slot) { gain = it }
        assertTrue(bus.prepare(slot))
        slot.play(clip)
        policy.focus(FocusChange.TRANSIENT_LOSS)
        bus.pause(true)
        bus.pause(true)
    }

    internal class Voice : AudioSlot {
        override val state = MutableStateFlow(ClipState())
        override val positionMs = START
        var starts = NO_STARTS

        override fun play(clip: PackKey) {
            starts++
            state.value = ClipState(clip, ClipPhase.PLAYING)
        }

        override fun pause() {
            state.value = state.value.copy(phase = ClipPhase.PAUSED)
        }

        override fun seek(positionMs: Long) = error("unexpected seek")

        override fun speed(value: ClipSpeed) = error("unexpected speed")
    }

    private companion object {
        const val NO_STARTS = 0
        const val START = 0L
        const val FULL = 1f
        const val ZERO = 0f
        const val HALF = 0.5f
        const val TWO = 2
    }
}
