package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier

/** The two lamps under real fingers. On the desk only: the repository's own helper has no pointer. */
class LampFingersTest {
    private val sent = mutableListOf<Target>()

    @Test
    fun oneFingerLowersTheLampUntilTheNumberCanBeTouched() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) play(PaperSample.pressed, tier) {
            val pad = nodes().single { it.description == "Pad" }.boundsInRoot
            fingers { click(pad.center) }
            assertEquals(emptyList<String>(), places("Pressed"))
            // The finger starts anywhere, here in a corner, and never leaves the sheet.
            fingers { down(pad.bottomRight - Offset(20f, 20f)); repeat(6) { moveBy(Offset(-12f, 0f)) } }
            assertEquals("$tier: nothing shows yet", 0, places("Pressed").size)
            fingers { repeat(3) { moveBy(Offset(-12f, 0f)) } }
            assertEquals("$tier: what shows can be touched, the finger still down", 2, places("Pressed").size)
            fingers { repeat(5) { moveBy(Offset(-12f, 0f)) }; up() }
            assertEquals(2, places("Pressed").size)
            val number = nodes().single { it.clickable && it.description.endsWith("3864") }.boundsInRoot
            fingers { click(number.center) }
            pick("Use this place")
            assertEquals(Target.Hotspot(AssetId("pad"), "number"), sent.last())
            // A drag that begins on the number is the lamp's, not a touch of the number.
            fingers { down(number.center); repeat(12) { moveBy(Offset(14f, 0f)) }; up() }
            assertEquals(emptyList<String>(), places("Pressed"))
            assertEquals(1, sent.size)
            sent.clear()
        }
    }

    @Test
    fun twoFingersZoomTheSheetAndLeaveTheLampAlone() = play(PaperSample.pressed, DeviceTier.LOW) {
        nodes().single { it.clickable && it.description == "Low lamp on the left" }.boundsInRoot.center.let { fingers { click(it) } }
        val pad = nodes().single { it.description == "Pad" }.boundsInRoot
        val before = nodes().first { it.description.endsWith("3864") && it.clickable }.boundsInRoot
        fingers {
            down(0, pad.center - Offset(30f, 0f)); down(1, pad.center + Offset(30f, 0f))
            repeat(6) { updatePointerBy(0, Offset(-10f, 0f)); updatePointerBy(1, Offset(10f, 0f)); move() }
            up(0); up(1)
        }
        val after = nodes().first { it.description.endsWith("3864") && it.clickable }.boundsInRoot
        assertTrue("$before $after", after.height > before.height * 1.5f)
        assertEquals(2, places("Pressed").size)
    }

    @Test
    fun aFingerOnTheRailRaisesTheLampBehindThePage() = play(PaperSample.lit, DeviceTier.LOW) {
        val rail = nodes().single { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null }.boundsInRoot
        fingers { down(rail.centerLeft + Offset(4f, 0f)); repeat(10) { moveBy(Offset(rail.width / 20, 0f)) } }
        assertEquals(1, places("").size)
        fingers { repeat(12) { moveBy(Offset(rail.width / 20, 0f)) }; up() }
        assertEquals(3, places("").size)
    }

    private fun play(question: Papers.Question, tier: DeviceTier, game: SpokenScreen.() -> Unit) = spokenScreen(
        {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalDeviceTier provides tier) {
                PaperSample.desk(question) { sent += it }.paperTool()
            }
        },
        game,
    )

    private fun SpokenScreen.places(start: String) = nodes().filter { it.clickable && it.description.isNotEmpty() && it.description.startsWith(start) }.map { it.description }
}
