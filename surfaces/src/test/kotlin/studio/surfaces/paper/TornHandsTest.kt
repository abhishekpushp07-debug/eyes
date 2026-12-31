package studio.surfaces.paper

import android.graphics.Color
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.story.TornEdge
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The torn page under real fingers, in the build that ships. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TornHandsTest {
    private var ticks = 0
    private lateinit var view: View

    @Test
    fun thePieceStaysUnderTheFingerHoweverItLies() {
        for (question in listOf(PaperSample.torn, PaperSample.upright(), PaperSample.upright(TornEdge.Side.LEFT))) {
            play(question, "near") {
                val start = piece().center
                val hand = hand()
                hand.down(listOf(start))
                for (way in listOf(Offset(20f, 0f), Offset(0f, 20f), Offset(10f, 5f))) {
                    hand.move(listOf(start + way))
                    val moved = piece().center - start - way
                    assertTrue(abs(moved.x) < 1.5f && abs(moved.y) < 1.5f, "$way: $moved")
                }
                hand.up()
            }
        }
    }

    @Test
    fun oneFingerBringsTheTrueHalfHomeAndTheStrangerStaysOutside() {
        for ((name, meets) in listOf("near" to true, "far" to false)) {
            play(PaperSample.torn, name) {
                assertFalse(says(USE))
                // Straight up against the held piece: it lies there, a little beside its place, and that is told first.
                drag(piece().center, Offset(0f, -160f))
                assertTrue(says(USE))
                assertTrue("moved along the tear" in state(), state())
                drag(piece().center, Offset(-22f, 24f))
                drag(piece().center, Offset(3f, -40f))
                assertEquals(meets, "The edges meet" in state(), "$name: ${state()}")
                assertEquals(!meets, "Light shows" in state(), "$name: ${state()}")
                assertTrue(says(USE))
            }
        }
    }

    @Test
    fun aPieceShovedFarAsideStillLiesBesideTheOtherOne() =
        play(PaperSample.torn, "far") {
            drag(piece().center, Offset(-330f, 0f))
            drag(piece().center, Offset(0f, -330f))
            assertFalse("The edges meet" in state(), state())
            assertTrue(piece().top > held().center.y, "${piece()} ${held()}")
        }

    @Test
    fun anUprightTearClosesInTheMiddleOfTheScreenFromBothSides() {
        for (question in listOf(PaperSample.upright(), PaperSample.upright(TornEdge.Side.LEFT))) {
            play(question, "near") {
                pick(LAY)
                advance(LONG)
                assertTrue("The edges meet" in state(), state())
                val both = listOf(piece(), held()).sortedBy { it.left }
                assertEquals(both.first().left, WIDTH - both.last().right, 1.5f)
                assertTrue(both.first().left >= 0f, "$both")
            }
        }
    }

    @Test
    fun aTurnToTheRightTakesTheFootOfAnUprightTearToTheLeft() =
        play(PaperSample.upright(), "near") {
            pick(LAY)
            advance(LONG)
            drag(piece().center, Offset(70f, 0f))
            turn(35f)
            val (top, foot) = ends()
            assertTrue(foot < top - FINGER, "Top at $top, foot at $foot")
            drag(piece().center, Offset(-120f, 0f))
            assertTrue(says(USE))
            assertTrue("crooked" in state(), state())
        }

    @Test
    fun aPieceTakenInTheMiddleOfItsSlideStaysUnderTheFinger() =
        play(PaperSample.torn, "near", still = false) {
            val dropped = piece()
            pick(LAY)
            advance(HALFWAY)
            hand().down(listOf(dropped.center))
            val taken = piece()
            assertTrue(taken.top < dropped.top, "$dropped $taken")
            assertEquals(taken, piece())
            assertFalse(says(USE))
            assertEquals(0, ticks)
        }

    @Test
    fun aTearThatClosesIsFeltOnceAndAStrangerNever() {
        for ((name, felt) in listOf("near" to 1, "far" to 0)) {
            ticks = 0
            play(PaperSample.torn, name, still = false) {
                pick(LAY)
                advance(LONG)
                assertTrue(says(USE))
                assertEquals(felt, ticks)
            }
        }
    }

    @Test
    fun aPieceLiesWhereItLayWhenTheGameIsOpenedAgain() {
        var registry = SaveableStateRegistry(null) { true }
        var open by mutableStateOf(true)
        val desk = PaperSample.desk(PaperSample.torn)
        spokenScreen({
            if (open) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { table { desk.paperTool() } }
            }
        }) {
            nodes()
                .last { "Half from the coat" in it.description }
                .activate()
            pick(LAY)
            advance(LONG)
            assertTrue("The edges meet" in state(), state())
            val lay = piece()
            registry = SaveableStateRegistry(registry.performSave()) { true }
            open = false
            assertEquals(emptyList(), nodes().filter { "Half" in it.description })
            open = true
            assertEquals(lay, piece())
            assertTrue("The edges meet" in state(), state())
        }
    }

    private fun play(
        question: Papers.Question,
        piece: String,
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) {
        val desk = PaperSample.desk(question)
        spokenScreen(
            { table(still) { desk.tornSurface(checkNotNull(desk.question.held.torn), TornOpening(piece)) } },
            game,
        )
    }

    @Composable
    private fun table(
        still: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        view = LocalView.current
        StudioTheme(dark = false, reduceMotion = still) {
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of("en"),
                LocalHapticPlayer provides { ticks++ },
                content = content,
            )
        }
    }

    private fun hand() = PaperHand(view)

    private fun SpokenScreen.drag(
        from: Offset,
        way: Offset,
    ) {
        with(hand()) {
            down(listOf(from))
            move(listOf(from + way))
            up()
        }
        advance(LONG)
    }

    private fun SpokenScreen.turn(degrees: Float) {
        val middle = piece().center
        val angle = Math.toRadians(degrees.toDouble()).toFloat()
        with(hand()) {
            down(listOf(middle - Offset(FINGER, 0f), middle + Offset(FINGER, 0f)))
            for (part in listOf(angle / 2, angle)) {
                val arm = Offset(cos(part), sin(part)) * FINGER
                move(listOf(middle - arm, middle + arm))
            }
            up()
        }
        advance(LONG)
    }

    /** The loose piece says how it lies. In the tray there is a small one of the same name that says nothing. */
    private fun SpokenScreen.loose(): SemanticsNode =
        nodes().single {
            "Half from" in it.description && it.config.getOrNull(SemanticsProperties.StateDescription) != null
        }

    private fun SpokenScreen.piece(): Rect = loose().boundsInRoot

    /** How far to the right the uppermost and the lowest point of the loose piece are drawn. Around it nothing is. */
    private fun SpokenScreen.ends(): List<Float> {
        val (piece, held) = piece() to held()
        val glass = drawn()
        val rows =
            (piece.top.toInt() until piece.bottom.toInt()).mapNotNull { y ->
                val ink = (held.right.toInt() + 1 until glass.width).filter { Color.alpha(glass.getPixel(it, y)) > 0 }
                ink.takeIf { it.isNotEmpty() }?.average()?.toFloat()
            }
        return listOf(rows.first(), rows.last())
    }

    private fun SpokenScreen.held(): Rect = nodes().single { "Upper half" in it.description }.boundsInRoot

    private fun SpokenScreen.state() = loose().config[SemanticsProperties.StateDescription]

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private companion object {
        const val LAY = "Lay it against the tear"
        const val USE = "Use this piece"
        const val HALFWAY = 80L
        const val LONG = 400L
        const val FINGER = 50f
        const val WIDTH = 412f
    }
}
