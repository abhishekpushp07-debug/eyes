package studio.ui.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.phoneColorRoles
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TokenNames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ColorsTest {
    @Test
    fun manifestRolesMatchTheColorTokenOverrides() {
        assertEquals(phoneColorRoles, TokenNames.toSet())
    }

    @Test
    fun everyTextPairMeetsNormalTextContrastInBothThemes() {
        for (palette in listOf(ColorTokens.Dark, ColorTokens.Light)) {
            val pairs = pairs(palette)
            val weakest = pairs.minOf { (text, background) -> contrast(text, background) }
            assertTrue(weakest >= NORMAL_TEXT_AA, "Minimum contrast $weakest")
            System.out.appendLine("${pairs.size} text pairs, minimum contrast $weakest")
        }
    }

    private fun pairs(colors: ColorTokens): List<Pair<Color, Color>> =
        with(colors) {
            val backgrounds = listOf(surface0, surface1, surface2, surface3, pill, bubbleIn, bubbleOut)
            val text =
                listOf(
                    onSurfaceHigh,
                    onSurfaceMedium,
                    onSurfaceLow,
                    accent,
                    link,
                    pin,
                    danger,
                    proofRight,
                    proofPartial,
                    proofWrong,
                )
            buildList {
                for (background in backgrounds) {
                    for (role in text) add(role to background)
                }
                add(onAccent to accent)
                add(onBubbleIn to bubbleIn)
                add(onBubbleOut to bubbleOut)
                add(onPaper to paper)
            }
        }

    private fun contrast(
        foreground: Color,
        background: Color,
    ): Float {
        val text = foreground.luminance() + FLARE
        val surface = background.luminance() + FLARE
        return maxOf(text, surface) / minOf(text, surface)
    }

    @Test
    fun accentOverrideIsIsolatedAndScrimAcceptsAlpha() {
        val base = ColorTokens.Dark
        val changed = base.withOverrides(mapOf("accent" to "#67bdC0"))
        assertTrue(changed.warnings.isEmpty())
        assertEquals(base.copy(accent = Color(ACCENT)), changed.value)
        assertEquals(Color(SCRIM), base.withOverrides(mapOf("scrim" to "#44000000")).value.scrim)
        assertEquals(ROLES, TokenNames.size)
        for (name in TokenNames) {
            val updated = base.withOverrides(mapOf(name to "#67bdC0"))
            assertTrue(updated.value != base && updated.warnings.isEmpty(), name)
        }
    }

    @Test
    fun badEntriesWarnAndLeaveOtherOverridesIntact() {
        val base = ColorTokens.Light
        val result = base.withOverrides(mapOf("unknown" to "#FFFFFF", "pill" to "#oops", "accent" to "#67BDC0"))
        assertEquals(base.copy(accent = Color(ACCENT)), result.value)
        assertTrue(result.warnings.all { it.severity == Severity.WARNING })
        assertEquals(
            listOf(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, ProblemCode.PARSE_VALUE_INVALID),
            result.warnings.map { it.code },
        )
    }

    private companion object {
        const val FLARE = 0.05f
        const val NORMAL_TEXT_AA = 4.5f
        const val ACCENT = 0xFF67BDC0L
        const val SCRIM = 0x44000000L
        const val ROLES = 24
    }
}
