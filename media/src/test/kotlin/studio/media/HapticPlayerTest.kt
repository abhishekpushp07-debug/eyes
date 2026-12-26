package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.haptics.Capabilities
import studio.media.haptics.HapticGate
import studio.media.haptics.HapticPlayer
import studio.media.haptics.HapticPriority
import studio.media.haptics.Playback
import studio.media.haptics.Primitive
import studio.media.haptics.Pulse
import studio.media.haptics.TouchOutput

internal class HapticPlayerTest {
    private val effects = mutableListOf<Playback>()
    private var cancellations = ZERO
    private val gate = HapticGate(interactive = true, systemEnabled = true, enabled = true, light = true)
    private val parts = listOf(Primitive(ID, FULL, ZERO))
    private val pulses = listOf(Pulse(DURATION, AMP), Pulse(DURATION, ZERO))
    private val hardware = Capabilities(true, true, setOf(ID), mapOf(ID to NATIVE))

    private fun player(caps: Capabilities) = HapticPlayer(caps, { effects.add(it) }, { cancellations++ })

    @Test
    fun noPermissionUsesOnlySystemTouchAndNeverCancelsTheVibrator() {
        val calls = mutableListOf<String>()
        for (permitted in listOf(false, true)) {
            val output = TouchOutput(permitted, { calls.add("wave") }, { calls.add("cancel") }, { calls.add("touch") })
            output.play(Playback.Waveform(pulses))
            output.stop()
        }
        assertEquals(listOf("touch", "wave", "cancel"), calls)
    }

    @Test
    fun choosesTheBestSupportedRepresentation() {
        val waveform = hardware.copy(supported = emptySet())
        val flat = waveform.copy(amplitudes = false)
        for (caps in listOf(hardware, waveform, flat, flat.copy(present = false))) {
            player(caps).request(HapticPriority.ORDINARY, parts, pulses, gate, START)
        }
        val composition = Playback.Composition(listOf(Primitive(ID, HALF, ZERO)))
        val scaled = Playback.Waveform(listOf(Pulse(DURATION, LIGHT), pulses.last()))
        val plain = Playback.Waveform(listOf(Pulse(DURATION, DEFAULT), pulses.last()))
        assertEquals(listOf(composition, scaled, plain), effects)
    }

    @Test
    fun aMissingPrimitiveUsesTheWholeWaveformAndRespectsLightHaptics() {
        val player = player(hardware)
        val mixed = parts + Primitive(MISSING_ID, FULL, DELAY, durationMs = NATIVE)
        val rest = Pulse(DELAY.toLong(), ZERO)
        val fallback = listOf(Pulse(DURATION, AMP), rest, Pulse(DURATION, AMP))
        val next = fallback.sumOf { it.durationMs }
        assertTrue(player.request(HapticPriority.ORDINARY, mixed, fallback, gate.copy(light = false), START))
        assertFalse(player.request(HapticPriority.ORDINARY, mixed, fallback, gate, next.dec()))
        assertTrue(player.request(HapticPriority.ORDINARY, mixed, fallback, gate, next))
        val lighter = listOf(Pulse(DURATION, LIGHT), rest, Pulse(DURATION, LIGHT))
        assertEquals(listOf(Playback.Waveform(fallback), Playback.Waveform(lighter)), effects)
    }

    @Test
    fun onlyHigherPriorityCanReplaceAndAnyDisabledGateCancels() {
        val player = player(hardware)

        fun request(
            priority: HapticPriority,
            settings: HapticGate = gate,
        ) = player.request(priority, parts, pulses, settings, START)
        assertTrue(request(HapticPriority.HEARTBEAT))
        assertFalse(request(HapticPriority.ORDINARY))
        assertTrue(request(HapticPriority.RING))
        assertFalse(request(HapticPriority.RING))
        assertFalse(request(HapticPriority.RING, gate.copy(interactive = false)))
        assertFalse(request(HapticPriority.RING, gate.copy(systemEnabled = false)))
        assertFalse(request(HapticPriority.RING, gate.copy(enabled = false)))
        assertEquals(TWO, cancellations)
        assertEquals(TWO, effects.size)
        verifyReentrantDispatch(hardware)
        verifyReentrantDispatch(hardware.copy(supported = emptySet()))
    }

    private fun verifyReentrantDispatch(caps: Capabilities) {
        lateinit var player: HapticPlayer
        val delivered = mutableListOf<Playback>()
        val cancelled = mutableListOf<Unit>()

        fun play(effect: Playback) {
            delivered.add(effect)
            val items =
                when (effect) {
                    is Playback.Composition -> effect.parts
                    is Playback.Waveform -> effect.pulses
                }
            assertThrows(UnsupportedOperationException::class.java) { (items as MutableList<*>).clear() }
            assertFalse(player.request(HapticPriority.ORDINARY, parts, pulses, gate, START))
        }
        player =
            HapticPlayer(caps, ::play) {
                cancelled.add(Unit)
                player.stop()
            }
        assertTrue(player.request(HapticPriority.RING, parts, pulses, gate, START))
        assertFalse(player.request(HapticPriority.ORDINARY, parts, pulses, gate, START))
        player.stop()
        assertEquals(ONE, delivered.size)
        assertEquals(ONE, cancelled.size)
    }

    @Test
    fun compositionReservesAllPrimitiveDurationsAndDelaysInsteadOfTheFallbackLength() {
        val player = player(hardware)
        val pattern = listOf(Primitive(ID, FULL, DELAY), Primitive(ID, FULL, ZERO))
        val end = DELAY.toLong() + NATIVE + NATIVE
        assertTrue(player.request(HapticPriority.RING, pattern, pulses, gate, START))
        assertFalse(player.request(HapticPriority.ORDINARY, parts, pulses, gate, end.dec()))
        assertTrue(player.request(HapticPriority.ORDINARY, parts, pulses, gate, end))
        assertEquals(ZERO, cancellations)
    }

    @Test
    fun unknownDurationsUseAWaveformUnlessThePatternCarriesTiming() {
        val player = player(hardware.copy(durationsMs = emptyMap()))
        assertTrue(player.request(HapticPriority.ORDINARY, parts, pulses, gate, START))
        assertTrue(effects.single() is Playback.Waveform)
        val timed = listOf(parts.first().copy(durationMs = NATIVE))
        assertTrue(player.request(HapticPriority.RING, timed, pulses, gate, START))
        assertTrue(effects.last() is Playback.Composition)
    }

    private companion object {
        const val NATIVE = 140
        const val DELAY = 80
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val START = 0L
        const val DURATION = 60L
        const val AMP = 120
        const val LIGHT = 60
        const val DEFAULT = -1
        const val FULL = 1f
        const val HALF = 0.5f
        const val ID = 1
        const val MISSING_ID = 2
    }
}
