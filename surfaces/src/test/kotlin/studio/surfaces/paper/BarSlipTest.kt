package studio.surfaces.paper

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.paper.TornTray.FRAME
import studio.surfaces.paper.TornTray.LONG
import studio.surfaces.spokenScreen

/** A slip that is held by two fingers, by a hand that is taken away, or caught while it flies. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BarSlipTest {
    private lateinit var view: View

    /** The same page once more: its bars lie where they lay, and a name still finds them. */
    @Test
    fun aNameFindsItsBarWhenTheQuestionIsAskedAgain() {
        var key by mutableStateOf("one")
        paperPage(PaperSample.covered, still = true, { view = it }, { key }) {
            nodes()
            key = "two"
            val from = name().center
            PaperHand(view).run {
                down(listOf(from))
                move(listOf(bar()))
                up()
            }
            advance(LONG)
            assertTrue(says(LONGER))
        }
    }

    /** It lies down where the finger that took it lets it go. The other one does not take over. */
    @Test
    fun whenTheFirstFingerGoesTheNameIsLaidAndLiesInItsPlace() =
        paperPage(PaperSample.covered, still = true, { view = it }) {
            val home = name()
            val apart = Offset(20f, 5f)
            val hand = PaperHand(view)
            hand.down(listOf(home.center, home.center + apart))
            hand.move(listOf(bar(), bar() + apart))
            hand.up(0)
            advance(LONG)
            assertTrue(says(LONGER))
            assertEquals(home, name())
            hand.move(listOf(Offset(200f, 400f)))
            assertEquals(home, name())
            hand.up()
            assertEquals(home, name())
        }

    /** A call comes in while the name is over a bar. Nobody let it go there. */
    @Test
    fun aHandThatIsTakenAwayLaysNothing() =
        paperPage(PaperSample.covered, still = true, { view = it }) {
            val home = name()
            val hand = PaperHand(view)
            hand.down(listOf(home.center))
            hand.move(listOf(bar()))
            assertNotEquals(home, name())
            hand.cancel()
            advance(LONG)
            assertFalse(says(LONGER))
            assertEquals(home, name())
        }

    @Test
    fun aSlipThatIsCaughtOnItsWayHomeStaysWithTheFinger() =
        paperPage(PaperSample.covered, still = false, { view = it }) {
            val home = name().center
            val hand = PaperHand(view)
            hand.down(listOf(home))
            hand.move(listOf(home - Offset(0f, 300f)))
            hand.up()
            advance(3 * FRAME)
            val way = Offset(3f, -5f)
            hand.down(listOf(home))
            hand.move(listOf(home + way))
            repeat(12) {
                advance(FRAME)
                val now = checkNotNull(names(initialNodes())).center - home
                assertTrue("$now", (now - way).getDistance() < 1f)
            }
            hand.up()
        }

    /** The size of the letters changes under the finger: it starts anew for the paper, which must not hang where it was. */
    @Test
    fun aPaperThatLosesItsFingerGoesHome() {
        for (paper in listOf<@Composable () -> Modifier>({ Modifier.slip { } }, { Modifier.tornLed() })) {
            var letters by mutableFloatStateOf(1f)
            spokenScreen({
                view = LocalView.current
                CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
                    Box(Modifier.size(80.dp).then(paper()).semantics { contentDescription = "Paper" })
                }
            }) {
                fun left() = nodes().single { it.description == "Paper" }.boundsInRoot.left
                val home = left()
                val hand = PaperHand(view)
                hand.down(listOf(Offset(40f, 40f)))
                hand.move(listOf(Offset(47f, 38f)))
                assertEquals(home + 7f, left())
                letters = 1.5f
                nodes()
                advance(LONG)
                assertEquals(home, left())
                hand.up()
            }
        }
    }

    private fun SpokenScreen.name(): Rect = checkNotNull(names(nodes()))

    private fun names(on: List<SemanticsNode>): Rect? =
        on.singleOrNull { it.clickable && it.label == "Weatherby" }?.boundsInRoot

    /** The one of six letters. */
    private fun SpokenScreen.bar(): Offset =
        nodes().first { it.clickable && "letters: 6" in it.description }.boundsInRoot.center

    private companion object {
        const val LONGER = "Weatherby is too long by 3"
    }
}
