package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.Quality
import studio.render.scene3d.filament.QualityController
import studio.render.scene3d.filament.QualityCut

internal class QualityTest {
    @Test
    fun budgetStepsNeverRaiseSpending() {
        val mid = QualityController(false) {}
        val reference = QualityController(true) {}
        for (step in QualityCut.entries) {
            mid.allowance(step)
            reference.allowance(step)
            assertMid(mid.current, step)
            assertReference(reference.current, step)
            for (quality in listOf(mid.current, reference.current)) {
                assertEquals(FLOOR, quality.dynamicFloor, EXACT)
                assertEquals(step == QualityCut.NONE, quality.idleTurn)
            }
        }
    }

    private fun assertMid(
        settings: Quality,
        cut: QualityCut,
    ) {
        assertEquals(if (cut == QualityCut.SCALE) REDUCED else MID, settings.scale, EXACT)
        assertTrue(settings.fxaa && settings.samples == NO_MSAA)
        assertEquals(MID_SHADOW, settings.shadowSize)
        assertFalse(settings.ambientOcclusion || settings.bloomStrength > OFF)
    }

    private fun assertReference(
        settings: Quality,
        cut: QualityCut,
    ) {
        val low = cut == QualityCut.MULTISAMPLING || cut == QualityCut.SCALE
        assertEquals(if (cut == QualityCut.SCALE) REDUCED else FULL, settings.scale, EXACT)
        assertEquals(low, settings.fxaa)
        assertEquals(if (low) NO_MSAA else MSAA, settings.samples)
        assertEquals(REFERENCE_SHADOW, settings.shadowSize)
        val shading = cut == QualityCut.NONE || cut == QualityCut.IDLE_TURN
        assertEquals(shading, settings.ambientOcclusion)
        assertEquals(shading, settings.bloomStrength > OFF)
    }

    @Test
    fun interruptedRestDefersRecoveryAndInvalidatesOnce() {
        val calls = mutableListOf<Unit>()
        val mid = QualityController(false) { calls += Unit }
        mid.motion(true, START)
        mid.motion(true, START)
        mid.motion(false, END)
        mid.restore(DUE.dec())
        assertFalse(mid.current.costlyEffectsAllowed)
        mid.motion(true, DUE.dec())
        mid.restore(DUE)
        assertNull(mid.restoreAtMs)
        assertEquals(listOf(Unit), calls)
        mid.motion(false, DUE)
        mid.restore(NEXT_DUE)
        mid.restore(NEXT_DUE)
        assertEquals(listOf(Unit, Unit), calls)
        assertTrue(mid.current.costlyEffectsAllowed)
        mid.allowance(QualityCut.SCALE)
        mid.allowance(QualityCut.SCALE)
        assertEquals(listOf(Unit, Unit, Unit), calls)
    }

    private companion object {
        const val MID = 0.85
        const val FULL = 1.0
        const val FLOOR = 0.6
        const val REDUCED = 0.7
        const val MID_SHADOW = 1024
        const val REFERENCE_SHADOW = 2048
        const val NO_MSAA = 1
        const val MSAA = 4
        const val EXACT = 0.0
        const val OFF = 0.0
        const val START = 0L
        const val END = 20L
        const val DUE = 220L
        const val NEXT_DUE = 420L
    }
}
