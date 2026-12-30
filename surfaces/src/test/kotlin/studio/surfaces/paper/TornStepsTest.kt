package studio.surfaces.paper

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.story.TornEdge
import studio.surfaces.SpokenScreen
import studio.surfaces.paper.TornTray.FRAME
import studio.surfaces.paper.TornTray.LONG
import studio.surfaces.paper.TornTray.NEAR
import studio.surfaces.spokenScreen

/** The second in which a piece is taken: no paper on the page jumps. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TornStepsTest {
    private lateinit var view: View

    /** It makes room for the second one from where it was seen last. Without motion it is on its side at once. */
    @Test
    fun theHeldHalfGoesToItsSideInSmallSteps() {
        for (question in listOf(PaperSample.torn, PaperSample.upright(TornEdge.Side.LEFT))) {
            for (still in listOf(true, false)) {
                play(question, still) {
                    val alone = held()
                    val from = thumb(NEAR).center
                    val hand = PaperHand(view)
                    hand.down(listOf(from))
                    hand.move(listOf(from - Offset(0f, 30f)))
                    val seen =
                        List(20) {
                            advance(FRAME)
                            held(initialNodes())
                        }
                    hand.up()
                    val whole = (seen.last().center - alone.center).getDistance()
                    val steps = (listOf(alone) + seen).zipWithNext { a, b -> (b.center - a.center).getDistance() }
                    assertTrue("$alone ${seen.last()}", whole > 50f)
                    if (still) {
                        assertEquals(seen.last(), seen.first())
                    } else {
                        assertTrue("$steps of $whole", steps.all { it < whole / 3 })
                    }
                }
            }
        }
    }

    /** Nobody knows yet what the finger wants. Taken, the paper in the tray lies in its place again: there is only one in the hand. */
    @Test
    fun thePaperInTheTrayGoesWithTheFirstStepOfTheFinger() {
        for (still in listOf(true, false)) {
            play(PaperSample.torn, still) {
                val home = paper(view)
                val hand = PaperHand(view)
                for (last in listOf(Offset(-3f, -5f), Offset(20f, -90f))) {
                    hand.down(listOf(home.center))
                    for (way in listOf(Offset(1f, -2f), Offset(-3f, -5f))) {
                        hand.move(listOf(home.center + way))
                        advance(FRAME)
                        assertTrue("$way", (paper(view).center - home.center - way).getDistance() < 1f)
                    }
                    hand.move(listOf(home.center + last))
                    if (last.y < -50f) advance(LONG).also { assertEquals(home, paper(view)) }
                    hand.up()
                    advance(LONG)
                    assertEquals(home, paper(view))
                    assertLies()
                }
            }
        }
    }

    /** The piece before is still sliding to its rest when the next one is taken. */
    @Test
    fun thePieceInTheHandIsOverEverythingUntilItRests() {
        val hand = TornHand()
        spokenScreen({
            view = LocalView.current
            Box(Modifier.size(80.dp).tornTaken(hand, NEAR) { })
        }) {
            nodes()
            val before = CoroutineScope(Dispatchers.Unconfined).launch { hand.rest { awaitCancellation() } }
            val finger = PaperHand(view)
            finger.down(listOf(Offset(40f, 60f)))
            finger.move(listOf(Offset(40f, 20f)))
            before.cancel()
            assertEquals(1f, hand.height)
            finger.up()
            assertEquals(0f, hand.height)
        }
    }

    private fun play(
        question: Papers.Question,
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) = paperPage(question, still, { view = it }, game = game)
}
