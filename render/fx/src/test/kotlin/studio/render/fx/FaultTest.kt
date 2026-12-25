package studio.render.fx

import org.junit.Test
import studio.render.fx.fault.FaultGate
import studio.render.fx.fault.Glitch
import studio.render.fx.fault.Shake
import studio.ui.kit.effects.DeviceTier
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FaultTest {
    @Test
    fun lateFramesUseTheRequestTimeAndCannotReplayAnExpiredFault() {
        val gate = FaultGate()
        for (id in listOf(Effects.GLITCH, Effects.SHAKE)) {
            val fault = assertNotNull(gate.request(id, COOLDOWN, false))
            assertEquals(FIRST, fault.elapsed(COOLDOWN))
            assertEquals(FRAME_MS, fault.elapsed(COOLDOWN + FRAME_MS))
            assertTrue(fault.active(fault.elapsed(COOLDOWN + fault.duration.dec())))
            assertFalse(fault.active(fault.elapsed(COOLDOWN + fault.duration)))
            assertFalse(fault.active(fault.elapsed(COOLDOWN + STOPPED_MS)))
            assertEquals(fault.duration, fault.elapsed(Long.MAX_VALUE))
        }
    }

    @Test
    fun onlyBoundCuesRunAndOnlyWhileActive() {
        val gate = FaultGate()
        assertNull(gate.request("member.removed", START, false))
        assertNull(gate.request(Effects.GLITCH, START, true))
        assertNull(gate.request(Effects.SHAKE, START, true))
        val pulse = assertNotNull(gate.request(Effects.GLITCH, START, false))
        assertTrue(pulse.active(pulse.duration.dec()))
        assertFalse(pulse.active(pulse.duration))
        assertNull(gate.request(Effects.GLITCH, COOLDOWN.dec(), false))
        assertNotNull(gate.request(Effects.GLITCH, COOLDOWN, false))
        val shake = assertNotNull(gate.request(Effects.SHAKE, START, false))
        for (ms in FIRST until shake.duration) assertTrue(abs(Shake.spring(ms)) <= LIMIT)
    }

    @Test
    fun api31UsesThreeJitterPositionsAndNoShader() {
        val registry = FxRegistry(ShaderCache({ error("unavailable") }, {}))
        val old = Conditions(OLD, DeviceTier.HIGH, ALL, false)
        assertEquals(Form.FALLBACK, registry.form(Effects.GLITCH, old))
        val fault = assertNotNull(FaultGate().request(Effects.GLITCH, START, false))
        registry.modifier(Effects.GLITCH, fault, old)
        assertEquals(FRAMES, (FIRST until fault.duration).map(Glitch::jitter).distinct().size)
    }

    private companion object {
        const val FRAME_MS = 16
        const val STOPPED_MS = 1_040L
        const val OLD = 31
        const val ALL = 4
        const val FIRST = 0
        const val FRAMES = 3
        const val LIMIT = 6f
        const val START = 0L
        const val COOLDOWN = 2_000L
    }
}
