package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.story.TornEdge
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.paper.TornTray.FAR
import studio.surfaces.paper.TornTray.FRAME
import studio.surfaces.paper.TornTray.LONG
import studio.surfaces.paper.TornTray.NEAR
import studio.surfaces.paper.TornTray.TOOTH
import kotlin.math.abs
import kotlin.test.assertNotNull

/** A piece goes from the tray to the table under one finger. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TornTrayTest {
    private lateinit var view: View

    /** The point the finger took stays under it, over the tray, over the other half and over the table. */
    @Test
    fun aPieceDraggedOffTheTrayNeverLeavesTheFinger() {
        val upright = listOf(TornEdge.Side.RIGHT, TornEdge.Side.LEFT).map(PaperSample::upright)
        for (question in upright + PaperSample.torn) {
            for (still in listOf(true, false)) {
                play(question, still) {
                    val thumb = thumb(NEAR)
                    val from = thumb.center + Offset(thumb.width * 0.2f, -thumb.height * 0.1f)
                    val hand = PaperHand(view)
                    hand.down(listOf(from))
                    for (way in 30..240 step 15) {
                        val at = from - Offset(0f, way.toFloat())
                        hand.move(listOf(at))
                        advance(FRAME)
                        val piece = assertNotNull(loose(), "$way").boundsInRoot
                        val held = piece.topLeft + Offset(piece.width * 0.7f, piece.height * 0.4f)
                        assertTrue("$way: $held, not $at", (held - at).getDistance() < 2f)
                    }
                    hand.up()
                }
            }
        }
    }

    @Test
    fun itGrowsFromItsSizeInTheTrayToItsSizeOnTheTable() {
        for (still in listOf(true, false)) {
            play(PaperSample.torn, still) {
                val thumb = thumb(NEAR)
                val hand = PaperHand(view)
                hand.down(listOf(thumb.center))
                val widths =
                    (30..240 step 15).map { way ->
                        hand.move(listOf(thumb.center - Offset(0f, way.toFloat())))
                        advance(FRAME)
                        // The other way to ask lets time pass.
                        checkNotNull(loose(initialNodes())).boundsInRoot.width
                    }
                hand.up()
                advance(LONG)
                val whole = checkNotNull(loose()).boundsInRoot.width
                assertEquals("$widths", whole, widths.last(), 1f)
                assertTrue("$whole", whole > 3 * thumb.width)
                if (still) {
                    assertTrue("$widths", widths.all { abs(it - whole) < 1f })
                } else {
                    assertTrue("$widths of ${thumb.width}", widths.first() < 2 * thumb.width)
                    assertTrue(
                        "$widths",
                        widths.zipWithNext().all { (before, next) ->
                            next - before in -1f..whole / 3
                        },
                    )
                }
            }
        }
    }

    /** One finger, never lifted, does the whole of it. */
    @Test
    fun oneDragBringsTheTrueHalfHomeAndTheStrangerNot() {
        for ((name, meets) in listOf(NEAR to true, FAR to false)) {
            play(PaperSample.torn) {
                val from = thumb(name).center
                val hand = PaperHand(view)
                hand.down(listOf(from))
                hand.move(listOf(from - Offset(0f, 200f)))
                val way = held().run { Offset(left, bottom - TOOTH) } - checkNotNull(loose()).boundsInRoot.topLeft
                hand.move(listOf(from - Offset(0f, 200f) + way))
                hand.up()
                advance(LONG)
                assertTrue(state(), says("Use this piece"))
                assertEquals("$name: ${state()}", meets, "The edges meet" in state())
            }
        }
    }

    /** So quick that no picture is drawn between the finger's coming and its going. */
    @Test
    fun aFlickPutsThePieceOnTheTable() {
        for (still in listOf(true, false)) {
            play(PaperSample.torn, still) {
                val from = thumb(NEAR).center
                PaperHand(view).run {
                    down(listOf(from))
                    move(listOf(from - Offset(10f, 150f)))
                    up()
                }
                advance(LONG)
                assertLies()
            }
        }
    }

    @Test
    fun aPieceLetGoOverTheTrayOrOverTheOtherHalfStillLiesOnTheTable() {
        for (question in listOf(PaperSample.torn, PaperSample.upright(), PaperSample.upright(TornEdge.Side.LEFT))) {
            for (way in listOf(30f, 500f, 780f)) {
                play(question) {
                    val from = thumb(NEAR).center
                    drag(from, from - Offset(0f, way))
                    assertLies()
                }
            }
        }
    }

    /** Once it is beside the other half it is paper among paper: the finger goes on over it, the piece stops at the tear. */
    @Test
    fun aPieceThatHasLandedIsPushedAndDoesNotPassOver() =
        play(PaperSample.torn) {
            val from = thumb(NEAR).center
            val hand = PaperHand(view)
            hand.down(listOf(from))
            hand.move(listOf(from - Offset(0f, 330f)))
            assertTrue(checkNotNull(loose()).boundsInRoot.top > held().bottom)
            hand.move(listOf(from - Offset(0f, 640f)))
            val piece = checkNotNull(loose()).boundsInRoot
            assertTrue("$piece ${held()}", piece.top > held().center.y)
            hand.up()
        }

    @Test
    fun aSidewaysDragMovesALongTrayAndTakesNothing() =
        play(many()) {
            val before = thumbs()
            drag(before[2].center, before[2].center - Offset(150f, 0f))
            assertNull(loose())
            // A tray that still rolls is only stopped by the next finger.
            advance(5 * LONG)
            val after = thumbs()
            // What is scrolled away has no place on the screen any more.
            assertTrue("$before $after", after.first().isEmpty && !before.first().isEmpty)
            val from = after.first { it.width == before.first().width }.center
            drag(from, from - Offset(0f, 200f))
            assertLies()
        }

    /** Nothing can be scrolled there, so a hand that sets out sideways has only one thing in mind. */
    @Test
    fun onAShortTrayTheHandMaySetOutSideways() =
        play(PaperSample.torn) {
            val from = thumb(NEAR).center
            PaperHand(view).run {
                down(listOf(from))
                move(listOf(from + Offset(80f, 0f)))
                move(listOf(from + Offset(80f, -200f)))
                up()
            }
            advance(LONG)
            assertLies()
        }

    /** The same page is asked about once more. The papers did not move, only the hand is a new one. */
    @Test
    fun aPieceCanBeTakenWhenTheQuestionIsAskedAgain() {
        var key by mutableStateOf("one")
        paperPage(PaperSample.torn, still = true, { view = it }, { key }) {
            for (next in listOf("two", "three")) {
                nodes()
                key = next
                val from = thumb(NEAR).center
                assertNull(loose())
                drag(from, from - Offset(0f, 200f))
                assertLies()
            }
        }
    }

    @Test
    fun aTapTakesAPieceAsBefore() =
        play(PaperSample.torn) {
            val from = thumb(NEAR).center
            drag(from, from + Offset(3f, -3f))
            assertLies()
        }

    /** The hand goes to the tray once more: for the other piece, and for the one that lies on the table. */
    @Test
    fun aPieceCanBeTakenWhileOneLiesOnTheTable() =
        play(PaperSample.torn) {
            for (name in listOf(NEAR, FAR, FAR)) {
                val from = thumb(name).center
                val hand = PaperHand(view)
                hand.down(listOf(from))
                hand.move(listOf(from - Offset(0f, 120f)))
                val piece = checkNotNull(loose())
                assertTrue(piece.description, name in piece.description)
                assertTrue(
                    "${piece.boundsInRoot}",
                    (piece.boundsInRoot.center - from + Offset(0f, 120f)).getDistance() < 2f,
                )
                hand.up()
                advance(LONG)
                assertLies()
            }
        }

    private fun play(
        question: Papers.Question,
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) = paperPage(question, still, { view = it }, game = game)

    /** Eight pieces are more than a screen is wide. */
    private fun many(): Papers.Question =
        PaperSample.torn.run {
            val near = others.last()
            Papers.Question(
                form,
                held,
                List(8) { Papers.Sheet(AssetId("near-$it"), near.source, near.size, torn = near.torn) },
            )
        }

    private fun SpokenScreen.drag(
        from: Offset,
        to: Offset,
    ) {
        PaperHand(view).run {
            down(listOf(from))
            move(listOf(to))
            // The piece is seen where it is let go. Without a picture in between this is the way of the flick.
            advance(FRAME)
            initialNodes()
            up()
        }
        advance(LONG)
    }
}
