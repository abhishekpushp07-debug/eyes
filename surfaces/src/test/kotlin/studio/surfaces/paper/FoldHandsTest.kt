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
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.math.abs

/** The letter and its envelope under a real finger, and what they tell whoever does not see them. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FoldHandsTest {
    private var ticks = 0
    private lateinit var view: View

    /** One crease lies a third from the top, the other a third from the foot. Each touch turns the nearer one, and turns it back. */
    @Test
    fun aFingerOnACreaseTurnsThatPanelAndTurnsItBack() =
        play {
            for ((part, folded) in listOf(
                0.3f to "210 by 198",
                0.7f to "210 by 99",
                0.7f to "210 by 198",
                0.3f to "210 by 297",
            )) {
                tap(letter().run { Offset(center.x, top + height * part) })
                assertTrue("$part: ${state()}", folded in state())
            }
        }

    /** A crease that is turned already offers to be opened, or whoever listens folds in circles. */
    @Test
    fun aCreaseSaysWhetherItWillFoldOrOpen() =
        play {
            assertEquals(listOf("Fold along crease 1", "Fold along crease 2"), creases().map { it.label })
            check(creases().first().action())
            advance(LONG)
            assertEquals(listOf("Open crease 1", "Fold along crease 2"), creases().map { it.label })
        }

    @Test
    fun aFingerPushesThePacketInAndFeelsTheBottomOnce() {
        for (still in listOf(true, false)) {
            ticks = 0
            play(still) {
                packed("Long envelope")
                val from = letter().center
                val hand = PaperHand(view)
                hand.down(listOf(from))
                hand.move(listOf(from + Offset(0f, 30f)))
                advance(FRAME)
                val before = letter().center.y
                hand.move(listOf(from + Offset(0f, 70f)))
                advance(FRAME)
                assertTrue("${letter().center.y - before}", abs(letter().center.y - before - 40f) < 1.5f)
                assertEquals(0, ticks)
                hand.move(listOf(from + Offset(0f, 400f)))
                advance(FRAME)
                hand.move(listOf(from + Offset(0f, 440f)))
                hand.up()
                advance(LONG)
                assertTrue(says("It goes in"))
                assertEquals("The bottom is felt once, still: $still", 1, ticks)
            }
        }
    }

    /** It was only lifted. Left hanging in the air it would look as if it stood out. */
    @Test
    fun aPacketThatNeverReachedTheMouthGoesBack() =
        play {
            packed("Long envelope")
            val home = letter()
            val hand = PaperHand(view)
            hand.down(listOf(home.center))
            hand.move(listOf(home.center + Offset(0f, 26f)))
            advance(FRAME)
            assertTrue("${letter()} $home", letter().top > home.top + 2f)
            hand.up()
            advance(LONG)
            assertEquals(home, letter())
            assertTrue(says("Slide it in"))
        }

    @Test
    fun whetherItWentInIsToldWithoutBeingAskedFor() =
        play {
            packed("Small envelope")
            press("Slide it in")
            assertEquals(listOf("Too wide by 50 mm"), live())
            packed("Long envelope", folds = 0)
            press("Slide it in")
            assertEquals(listOf("It goes in"), live())
        }

    private fun play(
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            view = LocalView.current
            StudioTheme(dark = false, reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalHapticPlayer provides { ticks++ },
                ) { PaperSample.desk(PaperSample.folded).paperTool() }
            }
        },
        game,
    )

    private fun SpokenScreen.packed(
        envelope: String,
        folds: Int = 2,
    ) {
        repeat(folds) {
            check(creases()[it].action())
            advance(LONG)
        }
        nodes().single { it.clickable && envelope in it.description }.activate()
        advance(LONG)
        ticks = 0
    }

    private fun SpokenScreen.press(label: String) {
        pick(label)
        advance(LONG)
    }

    private fun SpokenScreen.tap(at: Offset) {
        PaperHand(view).run {
            down(listOf(at))
            up()
        }
        advance(LONG)
    }

    private fun SpokenScreen.node(): SemanticsNode = nodes().first { it.description == "Letter" }

    private fun SpokenScreen.letter(): Rect = node().boundsInRoot

    private fun SpokenScreen.state(): String = node().config[SemanticsProperties.StateDescription]

    private fun SpokenScreen.creases() = node().config[SemanticsActions.CustomActions]

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private fun SpokenScreen.live(): List<String> =
        nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.map { it.label }

    private companion object {
        const val FRAME = 16L
        const val LONG = 600L
    }
}
