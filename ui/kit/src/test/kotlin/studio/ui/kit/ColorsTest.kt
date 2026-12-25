package studio.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.PhoneProfile
import studio.script.model.phoneColorRoles
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.Surface
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TokenNames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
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

    @Test
    fun renderedTriedChoiceHasNormalTextContrastAndStaysDisabledInBothThemes() {
        for (dark in listOf(true, false)) {
            val image = renderTriedChoice(dark)
            // Sample the chip face away from the short, left-aligned label.
            val background = Color(image.getPixel(image.width / HALVES, image.height / HALVES))
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, ORIGIN, image.width, ORIGIN, ORIGIN, image.width, image.height)
            val ratio = pixels.maxOf { contrast(Color(it), background) }
            assertTrue(ratio >= NORMAL_TEXT_AA, "Rendered tried choice contrast $ratio, dark=$dark")
            System.out.appendLine("Rendered tried choice contrast $ratio, dark=$dark")
        }
    }

    private fun renderTriedChoice(dark: Boolean): Bitmap =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get())
            controller.get().setContentView(view)
            view.setContent {
                StudioTheme(dark = dark, textScale = LARGE_TEXT) {
                    Surface { OptionChip("Tried", {}, tried = true) }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(MeasureSpec.makeMeasureSpec(PHONE_WIDTH, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
            view.layout(ORIGIN, ORIGIN, view.measuredWidth, view.measuredHeight)
            val owner = (view.getChildAt(ORIGIN) as RootForTest).semanticsOwner
            val nodes = owner.getAllSemanticsNodes(mergingEnabled = false)
            assertTrue(nodes.any { SemanticsProperties.Disabled in it.config })
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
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
    fun everyOverrideChangesOnlyItsOwnRole() {
        val base = ColorTokens.Dark
        val value = Color(ACCENT)
        val expected =
            mapOf(
                "surface0" to base.copy(surface0 = value),
                "surface1" to base.copy(surface1 = value),
                "surface2" to base.copy(surface2 = value),
                "surface3" to base.copy(surface3 = value),
                "onSurfaceHigh" to base.copy(onSurfaceHigh = value),
                "onSurfaceMedium" to base.copy(onSurfaceMedium = value),
                "onSurfaceLow" to base.copy(onSurfaceLow = value),
                "outline" to base.copy(outline = value),
                "accent" to base.copy(accent = value),
                "onAccent" to base.copy(onAccent = value),
                "danger" to base.copy(danger = value),
                "bubbleIn" to base.copy(bubbleIn = value),
                "bubbleOut" to base.copy(bubbleOut = value),
                "onBubbleIn" to base.copy(onBubbleIn = value),
                "onBubbleOut" to base.copy(onBubbleOut = value),
                "pill" to base.copy(pill = value),
                "link" to base.copy(link = value),
                "proofRight" to base.copy(proofRight = value),
                "proofPartial" to base.copy(proofPartial = value),
                "proofWrong" to base.copy(proofWrong = value),
                "pin" to base.copy(pin = value),
                "paper" to base.copy(paper = value),
                "onPaper" to base.copy(onPaper = value),
                "scrim" to base.copy(scrim = value),
            )
        assertEquals(TokenNames.toSet(), expected.keys)
        for ((name, colors) in expected) {
            val updated = base.withOverrides(mapOf(name to "#67bdC0"))
            assertEquals(colors, updated.value, name)
            assertTrue(updated.warnings.isEmpty(), name)
        }
        assertEquals(base.copy(scrim = Color(SCRIM)), base.withOverrides(mapOf("scrim" to "#44000000")).value)
    }

    @Test
    fun titleValidationReportsTheAuthoredRolesWithLowContrast() {
        val profile = PhoneProfile(dark = false, tokens = mapOf("accent" to "#6EC5BC", "bubbleOut" to "#155358"))
        val result = profile.validate(emptyList(), phoneColorRoles)
        val warnings = result.problemsOrEmpty()
        assertEquals(profile, result.getOrNull())
        assertEquals(listOf("phone.tokens.accent", "phone.tokens.bubbleOut"), warnings.map { it.ref?.file })
        assertTrue(warnings.all { it.severity == Severity.WARNING && "4.5:1" in it.message })
        val readable = PhoneProfile(dark = false, tokens = mapOf("accent" to "#005444"))
        assertTrue(readable.validate(emptyList(), phoneColorRoles).problemsOrEmpty().isEmpty())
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
        const val PHONE_WIDTH = 360
        const val LARGE_TEXT = 1.5f
        const val ORIGIN = 0
        const val HALVES = 2
    }
}
