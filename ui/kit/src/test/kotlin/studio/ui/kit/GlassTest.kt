package studio.ui.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Test
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.frostTint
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
        for (dark in listOf(true, false)) {
            val colors = if (dark) ColorTokens.Dark else ColorTokens.Light
            for (level in BASE..TOP) {
                val base = colors.surface(level)
                val flat = opaqueSurface(base, dark)
                assertEquals(OPAQUE, flat.alpha)
                assertInks(colors, flat, "opaque $level, dark=$dark")
                for (wallpaper in listOf(Color.Black, Color.White)) {
                    val frosted = frostTint(base).compositeOver(wallpaper)
                    assertInks(colors, frosted, "glass $level over $wallpaper, dark=$dark")
                }
            }
        }
    }

    private fun assertInks(
        colors: ColorTokens,
        background: Color,
        surface: String,
    ) {
        val inks =
            with(colors) {
                mapOf(
                    "high" to onSurfaceHigh,
                    "medium" to onSurfaceMedium,
                    "low" to onSurfaceLow,
                    "accent" to accent,
                    "link" to link,
                    "pin" to pin,
                    "danger" to danger,
                    "right" to proofRight,
                    "partial" to proofPartial,
                    "wrong" to proofWrong,
                )
            }
        for ((name, ink) in inks) assertTrue(ContrastCheck.readable(ink, background), "$name on $surface")
    }

    private companion object {
        const val LEGACY = 30
        const val MODERN = 31
        const val OPAQUE = 1f
        const val BASE = 0
        const val TOP = 3
    }
}
