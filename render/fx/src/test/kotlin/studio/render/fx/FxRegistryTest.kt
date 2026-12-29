package studio.render.fx

import android.graphics.Shader
import androidx.compose.ui.Modifier
import org.junit.Test
import studio.render.fx.fault.FaultGate
import studio.render.fx.grade.GradeParams
import studio.render.fx.grade.TensionGrade
import studio.ui.kit.effects.DeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

internal class FxRegistryTest {
    @Test
    fun everyFactoryHasAnOldDevicePath() {
        val registry = FxRegistry(ShaderCache({ error("A fallback must not compile") }, {}))
        val old = Conditions(OLD, DeviceTier.HIGH, ALL, false)
        assertEquals(setOf(Effects.GRADE, Effects.GLITCH, Effects.SHAKE, Effects.DEPTH, Effects.RELIEF), registry.ids)
        for (id in registry.ids) assertEquals(Form.FALLBACK, registry.form(id, old))
        val floor = old.copy(tier = DeviceTier.LOW)
        assertEquals(Form.NONE, registry.form(Effects.DEPTH, floor))
        assertEquals(Form.NONE, registry.form("unknown", floor))
        assertNotEquals(Form.FULL, registry.form(Effects.GRADE, floor))
    }

    @Test
    fun compilationIsCachedAndFailureIsLocalAndReportedOnce() {
        val failures = mutableListOf<String>()
        val attempts = mutableListOf<String>()
        val cache =
            ShaderCache(
                compile = { name ->
                    attempts.add(name)
                    require(name != TensionGrade.SOURCE)
                    name
                },
                failure = failures::add,
            )
        repeat(TWICE) {
            assertEquals(null, cache.get(TensionGrade.SOURCE))
            assertEquals(GLITCH, cache.get(GLITCH))
        }
        assertEquals(listOf(TensionGrade.SOURCE, GLITCH), attempts)
        assertEquals(listOf(TensionGrade.SOURCE), failures)
    }

    @Test
    fun badShaderDrawsItsFallbackWithoutDisablingTheSpring() {
        val failures = mutableListOf<String>()
        val registry = FxRegistry(ShaderCache<Shader>({ throw IllegalArgumentException() }, failures::add))
        val modern = Conditions(SHADER_API, DeviceTier.HIGH, ALL, false)
        val params = GradeParams({ PEAK })
        repeat(TWICE) { assertNotEquals(Modifier, registry.modifier(Effects.GRADE, params, modern)) }
        val shake = requireNotNull(FaultGate().request(Effects.SHAKE, START, false))
        assertNotEquals(Modifier, registry.modifier(Effects.SHAKE, shake, modern))
        assertEquals(listOf(TensionGrade.SOURCE), failures)
    }

    private companion object {
        const val START = 0L
        const val PEAK = 1f
        const val GLITCH = "fault/glitch.agsl"
        const val TWICE = 2
        const val OLD = 26
        const val ALL = 4
    }
}
