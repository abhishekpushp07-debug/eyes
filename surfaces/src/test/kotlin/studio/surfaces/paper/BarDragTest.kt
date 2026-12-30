package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme

/** A name goes to a black bar under the finger. */
@Suppress("MagicNumber") // Ways of a finger in pixels, and bars on a page that is written here.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BarDragTest {
    private val one = PaperSample.covered(listOf("Received by the clerk ██████ at the gate.", "The van came back."))
    private lateinit var view: View

    /** There is nothing to choose, so a name that is touched has only one place to go. */
    @Test
    fun onTheOnlyBarANameIsLaidAtOnce() {
        play(one) {
            assertTrue(says(START))
            tap(name("Lee").center)
            assertTrue(says("Lee is too short by 3"))
            assertFalse(says(START))
            tap(name("Norton").center)
            assertTrue(says("Norton covers it exactly"))
        }
        play(one) {
            val from = name("Weatherby").center
            drag(from, from - Offset(0f, 300f))
            assertTrue(says("Weatherby is too long by 3"))
        }
    }

    @Test
    fun aNameIsLaidOnTheBarItIsDroppedOn() {
        for ((bar, over) in listOf(6 to 3, 4 to 5)) {
            play(PaperSample.covered) {
                drag(name("Weatherby").center, bar(bar).center)
                assertTrue("$bar", says("Weatherby is too long by $over"))
                assertEquals(listOf(true, false), listOf(bar, 10 - bar).map { chosen(it) })
            }
        }
    }

    /** The slip in the hand hides what is under it. Near is good enough, as it is for a finger on a letter. */
    @Test
    fun aFingerBesideABarStillMeansIt() =
        play(PaperSample.covered) {
            val bar = bar(4)
            drag(name("Lee").center, Offset(bar.right + 15f, bar.center.y))
            assertTrue(says("Lee is too short by 1"))
        }

    /** The line that is left standing must be true: now a bar has to be touched. */
    @Test
    fun aNameDroppedOnNothingWaitsForABar() =
        play(PaperSample.covered) {
            drag(name("Norton").center, Offset(200f, 420f))
            assertTrue(says(START))
            assertFalse(chosen(6) || chosen(4))
            tap(bar(6).center)
            assertTrue(says("Norton covers it exactly"))
            // Another name goes over the bar that is touched, wherever it is let go, as it does with a tap.
            drag(name("Lee").center, Offset(200f, 420f))
            assertTrue(says("Lee is too short by 3"))
        }

    @Test
    fun aNameThatLiesOnOneBarCanBeTakenToTheOther() =
        play(PaperSample.covered) {
            drag(name("Norton").center, bar(6).center)
            drag(name("Norton").center, bar(4).center)
            assertTrue(says("Norton is too long by 2"))
        }

    @Test
    fun theSlipFollowsTheFingerAndLiesInItsPlaceAgain() {
        for (still in listOf(true, false)) {
            play(PaperSample.covered, still) {
                val home = name("Weatherby")
                val hand = PaperHand(view)
                hand.down(listOf(home.center))
                for (way in listOf(Offset(20f, -40f), Offset(-30f, -300f), Offset(60f, -80f))) {
                    hand.move(listOf(home.center + way))
                    advance(16)
                    assertTrue("$way", (name("Weatherby").center - home.center - way).getDistance() < 2f)
                }
                hand.up()
                advance(400)
                assertEquals(home, name("Weatherby"))
            }
        }
    }

    /** Too short a way to be a drag. The paper goes with it all the same, and what the finger does there is still a tap. */
    @Test
    fun theSlipFollowsFromTheFirstStepOfTheFinger() {
        for (still in listOf(true, false)) {
            play(one, still) {
                val home = name("Lee")
                // The first touch lays the name on the bar, the second one takes it away.
                for (laid in listOf(true, false)) {
                    val hand = PaperHand(view)
                    hand.down(listOf(home.center))
                    for (way in listOf(Offset(2f, -1f), Offset(3f, -5f))) {
                        hand.move(listOf(home.center + way))
                        advance(16)
                        assertTrue("$way", (name("Lee").center - home.center - way).getDistance() < 1f)
                    }
                    hand.up()
                    advance(400)
                    assertEquals(home, name("Lee"))
                    assertEquals(laid, says("Lee is too short by 3"))
                }
            }
        }
    }

    /** What is scrolled out of the page is not under any finger, though it would lie behind the names. */
    @Test
    fun aBarThatIsScrolledAwayTakesNoName() {
        val rows = (8..30).first { rows -> hidden(rows) }
        play(page(rows)) {
            val names = name("Norton")
            val across = bars().single { !it.isEmpty }.center.x
            for (y in names.top.toInt() - 8..names.bottom.toInt() + 100 step 12) {
                drag(name("Norton").center, Offset(across, y.toFloat()))
                assertTrue("$y", says(START))
            }
        }
    }

    /** A black bar in the first row and one in the last. */
    private fun page(rows: Int) =
        PaperSample.covered(List(rows) { if (it % (rows - 1) == 0) "The clerk ██████ was here." else "It came back." })

    private fun hidden(rows: Int): Boolean {
        var hidden = false
        play(page(rows)) { hidden = bars().any { it.isEmpty } }
        return hidden
    }

    private fun play(
        question: Papers.Question,
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) {
        val desk = PaperSample.desk(question)
        spokenScreen({
            view = LocalView.current
            StudioTheme(dark = false, reduceMotion = still) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { desk.paperTool() }
            }
        }, game)
    }

    private fun SpokenScreen.tap(at: Offset) = drag(at, at)

    private fun SpokenScreen.drag(
        from: Offset,
        to: Offset,
    ) {
        PaperHand(view).run {
            down(listOf(from))
            move(listOf(to))
            up()
        }
        advance(400)
    }

    private fun SpokenScreen.name(word: String): Rect = nodes().single { it.clickable && it.label == word }.boundsInRoot

    private fun SpokenScreen.bars(): List<Rect> =
        nodes().filter { it.clickable && COVERED in it.description }.map { it.boundsInRoot }

    private fun SpokenScreen.bar(letters: Int): Rect =
        nodes().single { it.clickable && "$COVERED $letters" in it.description }.boundsInRoot

    private fun SpokenScreen.chosen(letters: Int): Boolean =
        nodes()
            .single { it.clickable && "$COVERED $letters" in it.description }
            .config
            .getOrNull(SemanticsProperties.Selected) == true

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private companion object {
        const val START = "Touch a black bar"
        const val COVERED = "Covered, letters:"
    }
}
