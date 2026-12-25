package studio.render.fx

import org.junit.Test
import studio.render.fx.governor.Allowance
import studio.render.fx.governor.Governor
import studio.render.fx.governor.Reason
import studio.render.fx.governor.Thermal
import studio.ui.kit.effects.DeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GovernorTest {
    @Test
    fun sustainedPressureAndRecoveryRespectTheirExactThresholds() {
        val governor = Governor(DeviceTier.HIGH)
        assertFalse(governor.update(START, BURST, Thermal.NORMAL))
        assertFalse(governor.update(SHED.dec(), BURST, Thermal.NORMAL))
        assertTrue(governor.update(SHED, BURST, Thermal.NORMAL))
        assertEquals(Reason.JANK, governor.reason)
        assertEquals(MID, governor.allowance.level)
        assertFalse(governor.update(SHED, CLEAN, Thermal.NORMAL))
        assertFalse(governor.update(SHED + RECOVER.dec(), CLEAN, Thermal.NORMAL))
        assertTrue(governor.update(SHED + RECOVER, CLEAN, Thermal.NORMAL))
        assertEquals(Reason.RECOVERY, governor.reason)
        assertEquals(FULL, governor.allowance.level)
    }

    @Test
    fun evenNavigationCannotChangeQualityMidGesture() {
        val governor = Governor(DeviceTier.STANDARD)
        assertEquals(MID, governor.allowance.level)
        governor.touch(true, START)
        assertFalse(governor.update(START, CLEAN, Thermal.THROTTLED, screenChanged = true))
        governor.touch(false, START)
        assertFalse(governor.update(IDLE.dec(), CLEAN, Thermal.THROTTLED))
        assertTrue(governor.update(IDLE, CLEAN, Thermal.THROTTLED))
        assertEquals(Reason.THERMAL, governor.reason)
        assertEquals(GLASS, governor.allowance.level)
        assertFalse(governor.update(IDLE.inc(), CLEAN, Thermal.THROTTLED))
        assertFalse(governor.update(RECOVER, CLEAN, Thermal.LIGHT))
    }

    @Test
    fun navigationMayApplyQueuedHeatAndNoTierExceedsItsCeiling() {
        val governor = Governor(DeviceTier.LOW)
        assertEquals(FLOOR, governor.allowance.level)
        governor.touch(true, START)
        governor.touch(false, START)
        assertFalse(governor.update(START, CLEAN, Thermal.THROTTLED))
        assertTrue(governor.update(START, CLEAN, Thermal.THROTTLED, screenChanged = true))
        governor.update(START, CLEAN, Thermal.NORMAL)
        assertTrue(governor.update(RECOVER, CLEAN, Thermal.NORMAL))
        assertFalse(governor.update(RECOVER + RECOVER, CLEAN, Thermal.NORMAL))
        assertEquals(FLOOR, governor.allowance.level)
    }

    @Test
    fun sheddingIsMonotoneAndTheLastStepDropsBothOptionalLayers() {
        val levels = (NONE..FULL).map(::Allowance)
        assertEquals(FULL, levels.first(Allowance::grain).level)
        assertEquals(MID, levels.first(Allowance::depth).level)
        assertEquals(GLASS, levels.first(Allowance::blur).level)
        assertEquals(FLOOR, levels.first(Allowance::shader).level)
        assertEquals(FLOOR, levels.first(Allowance::idle3d).level)
    }

    private companion object {
        const val START = 0L
        const val IDLE = 500L
        const val SHED = 3_000L
        const val RECOVER = 30_000L
        const val BURST = 0.081
        const val CLEAN = 0.0
        const val FULL = 4
        const val MID = 3
        const val GLASS = 2
        const val FLOOR = 1
        const val NONE = 0
    }
}
