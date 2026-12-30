package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme

/** A mark that the low lamp shows, under a real finger. The same finger also draws the lamp. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LightTouchTest {
    private val dent = checkNotNull(PaperSample.pressed.held.relief).dents.first().place
    private lateinit var view: View

    /** Near both of its ends, as they lie on the paper: a place that has slipped to the side would miss one of them. */
    @Test
    fun aFingerFindsTheMarkWhereItIsSeen() {
        for (part in listOf(0.1, 0.9)) {
            play {
                low()
                assertFalse(chosen())
                tip(on(part))
                assertTrue("At $part of its width", chosen())
            }
        }
    }

    /** The hand that draws the lamp goes over the whole page. What lies under it is not chosen by that. */
    @Test
    fun aLampThatIsDrawnAcrossAMarkDoesNotChooseIt() =
        play {
            low()
            val from = on(0.5)
            PaperHand(view).run {
                down(listOf(from))
                move(listOf(from - Offset(60f, 0f)))
                up()
            }
            advance(LONG)
            assertTrue(nodes().any { it.clickable && it.description.startsWith("Pressed") })
            assertFalse(chosen())
        }

    /** Whoever listens stands on the page. He need not look for the four small buttons under it. */
    @Test
    fun thePageItselfSendsTheLampToEveryStop() =
        play {
            val stops = listOf("Lamp overhead", "Low lamp on the left", "Low lamp at the top", "Low lamp on the right")
            assertEquals(stops, page().config[SemanticsActions.CustomActions].map { it.label })
            for (stop in stops.drop(1) + stops.first()) {
                check(page().config[SemanticsActions.CustomActions].single { it.label == stop }.action())
                advance(LONG)
                val told = nodes().first { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.description
                assertTrue(told, told.startsWith(stop))
            }
        }

    /** With two fingers the sheet comes nearer. The lamp stays, and the mark is still where it is seen. */
    @Test
    fun onASheetThatIsMadeLargerTheMarkIsStillUnderTheFinger() =
        play {
            low()
            val before = mark().boundsInRoot
            val middle = on(0.5)
            PaperHand(view).run {
                down(listOf(middle - Offset(30f, 0f), middle + Offset(30f, 0f)))
                move(listOf(middle - Offset(50f, 0f), middle + Offset(50f, 0f)))
                up()
            }
            advance(LONG)
            assertFalse("Two fingers choose nothing", chosen())
            val now = mark().boundsInRoot
            assertTrue("$before $now", now.height > before.height * 1.3f)
            assertTrue("$now", now.contains(middle))
            tip(middle)
            assertTrue(chosen())
        }

    private fun SpokenScreen.low() {
        nodes().single { it.clickable && it.description == "Low lamp on the left" }.activate()
        advance(LONG)
    }

    private fun SpokenScreen.mark(): SemanticsNode =
        nodes().single { it.clickable && it.description == "Pressed into the paper: No 3864" }

    private fun SpokenScreen.page(): SemanticsNode = nodes().single { it.description == "Pad" }

    /** A point of the mark on the paper, by the numbers that stand in the binding. */
    private fun SpokenScreen.on(part: Double): Offset =
        page().boundsInRoot.run { at(dent.x + dent.width * part, dent.y + dent.height / 2) }

    private fun Rect.at(
        x: Double,
        y: Double,
    ) = Offset(left + width * x.toFloat(), top + height * y.toFloat())

    private fun SpokenScreen.tip(at: Offset) {
        PaperHand(view).run {
            down(listOf(at))
            up()
        }
        advance(LONG)
    }

    private fun SpokenScreen.chosen() = nodes().any { it.clickable && it.label == "Use this place" }

    private fun play(game: SpokenScreen.() -> Unit) =
        spokenScreen(
            {
                view = LocalView.current
                StudioTheme(dark = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        PaperSample.desk(PaperSample.pressed).paperTool()
                    }
                }
            },
            game,
        )

    private companion object {
        const val LONG = 900L
    }
}
