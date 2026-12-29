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
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class VoiceBusTest {
    private val clip = checkNotNull(PackKey.parse("pack://mini/one"))
    private var granted = true
    private var now = START
    private var gain = FULL
    private val policy = FocusPolicy()
    private val bus = VoiceBus(policy, { now }, { granted })
    private val slot = Voice()
    private var silenced = NO_STARTS
    private var freed = NO_STARTS
    private var level = ZERO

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

    @Test
    fun aLeaseAndANoteSilenceEachOther() {
        bus.attach(slot) { gain = it }
        assertTrue(bus.prepare(slot))
        slot.play(clip)
        val film = checkNotNull(lease())
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
        assertTrue(bus.inUse)
        assertFalse(bus.speaks(slot))
        bus.regain()
        assertEquals(ClipPhase.PAUSED, slot.state.value.phase)
        bus.volume(HALF)
        assertEquals(HALF, level)
        assertTrue(bus.prepare(slot))
        assertEquals(ONE, silenced)
        assertFalse(bus.inUse)
        film.close()
        assertEquals(NO_STARTS, freed)
        bus.volume(FULL)
        assertEquals(HALF, level)
        assertTrue(bus.speaks(slot))
    }

    @Test
    fun aClosedLeaseGivesTheSlotBackOnce() {
        val film = checkNotNull(lease())
        film.close()
        film.close()
        assertEquals(ONE, freed)
        assertEquals(NO_STARTS, silenced)
        assertFalse(bus.inUse)
        bus.attach(slot) { gain = it }
        assertTrue(bus.prepare(slot))
    }

    @Test
    fun aLeaseThatNobodyClosedCannotBlockTheNext() {
        val gone = checkNotNull(lease())
        val next = checkNotNull(lease())
        assertEquals(ONE, silenced)
        gone.close()
        assertTrue(bus.inUse)
        assertEquals(NO_STARTS, freed)
        next.close()
        assertFalse(bus.inUse)
    }

    @Test
    fun aCallTheBackgroundAndTheEndOfTheTitleSilenceALeaseForGood() {
        for (end in listOf({ bus.pause(true) }, { bus.pause(false) }, bus::disconnect)) {
            silenced = NO_STARTS
            checkNotNull(lease())
            end()
            bus.regain()
            assertEquals(ONE, silenced)
            assertFalse(bus.inUse)
        }
        granted = false
        assertNull(lease())
        granted = true
        policy.foreground(false)
        assertNull(lease())
        assertFalse(bus.inUse)
    }

    @Test
    fun besideALeaseThatIsAloneMusicIsSilentAndNoLongerThanThat() {
        for (end in listOf({ bus.pause(true) }, bus::disconnect, { policy.unplug(true).also { bus.pause(false) } })) {
            checkNotNull(lease(alone = true))
            policy.speaking(true)
            assertEquals(ZERO, policy.plan(Bus.AMBIENT).gain)
            assertEquals(FULL, policy.plan(Bus.CLIP).gain)
            end()
            assertEquals(FULL, policy.plan(Bus.AMBIENT).gain)
            checkNotNull(lease())
            policy.speaking(true)
            val low = policy.plan(Bus.AMBIENT).gain
            assertTrue(low > ZERO && low < HALF)
        }
    }

    @Test
    fun neitherAFilmNorANoteSilencesACall() {
        bus.attach(slot) { gain = it }
        val call = checkNotNull(lease(call = true))
        assertNull(lease())
        assertNull(lease(alone = true))
        assertFalse(bus.prepare(slot))
        // Another page with notes comes and goes.
        bus.attach(Voice()) { gain = it }
        bus.release()
        assertEquals(NO_STARTS, silenced)
        assertTrue(bus.inUse)
        bus.volume(HALF)
        assertEquals(HALF, level)
        checkNotNull(lease(call = true))
        assertEquals(ONE, silenced)
        call.close()
        assertTrue(bus.inUse)
    }

    @Test
    fun whenTheCallIsOverNothingBurstsOut() {
        bus.attach(slot) { gain = it }
        val call = checkNotNull(lease(call = true))
        var film = ZERO
        val ask = { bus.lease({}, { film = it }, alone = false, call = false) {} }
        assertNull(ask())
        call.close()
        bus.regain()
        bus.volume(FULL)
        bus.tick()
        assertEquals(ZERO, film)
        assertEquals(NO_STARTS, slot.starts)
        assertFalse(bus.inUse)
        // He presses play again.
        checkNotNull(ask())
        assertEquals(FULL, film)
    }

    @Test
    fun aPageOfNotesThatClosesLeavesTheFilmItsVoiceAndItsQuiet() {
        bus.attach(slot) { gain = it }
        checkNotNull(lease())
        policy.speaking(true)
        bus.release()
        assertEquals(NO_STARTS, silenced)
        assertTrue(policy.plan(Bus.AMBIENT).gain < FULL)
    }

    private fun lease(
        alone: Boolean = false,
        call: Boolean = false,
    ) = bus.lease({ silenced++ }, { level = it }, alone, call) { freed++ }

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
        const val ONE = 1
        const val START = 0L
        const val FULL = 1f
        const val ZERO = 0f
        const val HALF = 0.5f
        const val TWO = 2
    }
}
