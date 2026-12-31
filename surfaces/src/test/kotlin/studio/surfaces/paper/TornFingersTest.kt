package studio.surfaces.paper

import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.paper.TornTray.FAR
import studio.surfaces.paper.TornTray.FRAME
import studio.surfaces.paper.TornTray.LONG
import studio.surfaces.paper.TornTray.NEAR
import studio.surfaces.paper.TornTray.TOOTH

/** While one finger carries a piece from the tray, another one is on the screen. The piece belongs to the first. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TornFingersTest {
    private lateinit var view: View

    /** It is so near that it would close by itself if somebody let it go. */
    @Test
    fun aSecondFingerOnThePieceMovesAndSettlesNothing() =
        carried { hand, at ->
            val other = at + Offset(60f, 40f)
            hand.more(other)
            // Fast, so that one step of it can be seen.
            hand.move(listOf(at, other + Offset(-200f, 160f)))
            assertHeld(at)
            hand.up(1)
            assertHeld(at)
        }

    /** Two more fingers turn a piece that lies on the table. This one is in the air and hangs as the first finger took it. */
    @Test
    fun twoMoreFingersTurnNothingThatTheFirstOneCarries() =
        carried { hand, at ->
            val upright = checkNotNull(loose()).boundsInRoot
            val left = at + Offset(-60f, 40f)
            val right = at + Offset(60f, 40f)
            hand.more(left)
            hand.more(right)
            for (turn in listOf(20f, 40f)) {
                hand.move(listOf(at, left + Offset(0f, turn), right - Offset(0f, turn)))
                assertHeld(at)
                val piece = checkNotNull(loose()).boundsInRoot
                assertEquals("Turned by $turn", upright.width, piece.width, 1f)
                assertEquals("Turned by $turn", upright.height, piece.height, 1f)
            }
            hand.up(2)
            hand.up(1)
            assertHeld(at)
        }

    @Test
    fun aSecondFingerOnTheWordLaysNothing() =
        carried { hand, at ->
            hand.more(nodes().single { it.clickable && "Lay it" in it.label }.boundsInRoot.center)
            hand.up(1)
            assertHeld(at)
        }

    @Test
    fun aSecondFingerThatTouchesTheOtherPieceChangesNothing() =
        carried { hand, at ->
            hand.more(thumb(FAR).center)
            hand.up(1)
            assertHeld(at)
        }

    @Test
    fun aSecondFingerThatDragsTheOtherPieceTakesNothing() =
        carried { hand, at ->
            val other = thumb(FAR).center
            hand.more(other)
            hand.move(listOf(at, other - Offset(0f, 150f)))
            assertHeld(at)
            hand.up(1)
            assertHeld(at)
        }

    /** Two fingers on one paper. The one that took it lets it go, and the other one does not take over. */
    @Test
    fun whenTheFirstFingerGoesThePieceIsLetGo() =
        play(true) {
            val from = thumb(NEAR).center
            val both = listOf(from, from + Offset(25f, 15f))
            val hand = PaperHand(view)
            hand.down(both)
            hand.move(both.map { it - Offset(0f, 330f) })
            hand.up(0)
            advance(LONG)
            assertLies()
            val lies = checkNotNull(loose()).boundsInRoot
            hand.move(listOf(both.last() - Offset(80f, 250f)))
            assertEquals(lies, checkNotNull(loose()).boundsInRoot)
            hand.up()
            advance(LONG)
            assertEquals(lies, checkNotNull(loose()).boundsInRoot)
        }

    @Test
    fun whenTheFirstFingerGoesBeforeItTookThePieceNothingIsTaken() =
        play(true) {
            val from = thumb(NEAR).center
            val both = listOf(from, from + Offset(25f, 15f))
            val hand = PaperHand(view)
            hand.down(both)
            hand.up(0)
            hand.move(listOf(both.last() - Offset(0f, 200f)))
            assertNull(loose())
            hand.up()
        }

    /** Back at the tray while the piece before still grows: the new one grows from its own size. */
    @Test
    fun aHandQuickerThanThePaperHoldsOnlyTheNewPiece() =
        play(false) {
            val thumb = thumb(FAR)
            PaperHand(view).run {
                val from = thumb(NEAR).center
                down(listOf(from))
                move(listOf(from - Offset(0f, 150f)))
                advance(5 * FRAME)
                initialNodes()
                up()
            }
            val hand = PaperHand(view)
            hand.down(listOf(thumb.center))
            val widths =
                (30..240 step 15).map { way ->
                    hand.move(listOf(thumb.center - Offset(0f, way.toFloat())))
                    advance(FRAME)
                    checkNotNull(loose(initialNodes())).boundsInRoot.width
                }
            hand.up()
            assertTrue("$widths of ${thumb.width}", widths.first() < 2 * thumb.width)
            val steps = widths.zipWithNext { before, next -> next - before }
            assertTrue("$widths", steps.all { it in -1f..widths.last() / 3 })
        }

    /** A finger has brought the true half to within a hair of its place and holds it there. */
    private fun carried(second: SpokenScreen.(PaperHand, Offset) -> Unit) =
        play(false) {
            val from = thumb(NEAR).center - Offset(0f, 200f)
            val hand = PaperHand(view)
            hand.down(listOf(thumb(NEAR).center))
            hand.move(listOf(from))
            advance(LONG)
            val place = held().run { Offset(left, bottom - TOOTH) } - checkNotNull(loose()).boundsInRoot.topLeft
            val at = from + place + Offset(6f, 8f)
            hand.move(listOf(at))
            assertHeld(at)
            second(hand, at)
            hand.move(listOf(at + Offset(0f, 5f)))
            assertHeld(at + Offset(0f, 5f))
            hand.up()
            advance(LONG)
            assertLies()
        }

    /**
     * Its middle was taken, so its middle is under the finger, in every frame. It is looked at as it lies: a new layout, as the
     * other ways to ask bring one, puts it back into the hand and hides that it was gone.
     */
    private fun SpokenScreen.assertHeld(at: Offset) =
        repeat(15) {
            advance(FRAME)
            val piece = checkNotNull(loose((view as RootForTest).semanticsOwner.getAllSemanticsNodes(true)))
            assertTrue(piece.description, NEAR in piece.description)
            assertTrue("${piece.boundsInRoot.center}, not $at", (piece.boundsInRoot.center - at).getDistance() < 2f)
        }

    private fun play(
        still: Boolean,
        game: SpokenScreen.() -> Unit,
    ) = paperPage(PaperSample.torn, still, { view = it }, game = game)
}
