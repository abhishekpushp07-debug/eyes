package studio.ui.kit

import androidx.compose.ui.graphics.luminance
import org.junit.Test
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.opaqueSurface
import studio.ui.kit.effects.permitsBlur
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GlassTest {
    @Test
    fun lowTierAndOlderPhonesUseReadableOpaqueSurfaces() {
        assertFalse(permitsBlur(DeviceTier.LOW, MODERN))
        assertFalse(permitsBlur(DeviceTier.HIGH, LEGACY))
        assertTrue(permitsBlur(DeviceTier.STANDARD, MODERN))
        for (colors in listOf(ColorTokens.Dark, ColorTokens.Light)) {
            for (level in LEVELS) {
                val surface = opaqueSurface(colors.surface(level), colors == ColorTokens.Dark)
                assertEquals(OPAQUE, surface.alpha)
                val a = colors.onSurfaceHigh.luminance()
                val b = surface.luminance()
                assertTrue((maxOf(a, b) + OFFSET) / (minOf(a, b) + OFFSET) >= AA)
            }
        }
    }

    private companion object {
        const val LEGACY = 30
        const val MODERN = 31
        const val OFFSET = 0.05f
        const val AA = 4.5f
        const val OPAQUE = 1f
        const val BASE = 0
        const val TOP = 3
        val LEVELS = BASE..TOP
    }
}
