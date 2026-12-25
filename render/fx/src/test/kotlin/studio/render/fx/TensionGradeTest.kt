package studio.render.fx

import org.junit.Test
import studio.render.fx.grade.TensionGrade
import studio.ui.kit.effects.DeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TensionGradeTest {
    @Test
    fun gradientOnApi31AndBoundedUniforms() {
        val registry = FxRegistry(ShaderCache({ error("unused") }, {}))
        val old = Conditions(OLD, DeviceTier.HIGH, ALL, false)
        assertEquals(Form.FALLBACK, registry.form(Effects.GRADE, old))
        assertEquals(Form.FULL, registry.form(Effects.GRADE, old.copy(api = SHADER_API)))
        checkUniforms(ZERO, ZERO, ZERO)
        checkUniforms(START, ZERO, ZERO)
        checkUniforms(MIDPOINT, HALF_EDGE, HALF_GRAIN)
        checkUniforms(PEAK, EDGE, GRAIN)
        checkUniforms(Float.NaN, ZERO, ZERO)
        assertTrue(TensionGrade.PERIOD_MS * MAX_FPS >= SECOND_MS)
    }

    private fun checkUniforms(
        level: Float,
        edge: Float,
        grain: Float,
    ) {
        assertEquals(edge, TensionGrade.darkness(level), ERROR)
        assertEquals(grain, TensionGrade.grain(level, true), ERROR)
        assertEquals(ZERO, TensionGrade.grain(level, false))
    }

    private companion object {
        const val OLD = 31
        const val ALL = 4
        const val MAX_FPS = 24
        const val SECOND_MS = 1_000L
        const val ERROR = 0.000001f
        const val ZERO = 0f
        const val START = 0.2f
        const val MIDPOINT = 0.6f
        const val PEAK = 1f
        const val EDGE = 0.38f
        const val HALF_EDGE = 0.19f
        const val GRAIN = 0.04f
        const val HALF_GRAIN = 0.02f
    }
}
