package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.query.OptionView
import studio.ui.phone.call.CallErrand
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A small cheap phone with large words, with and without the bars that take their part of it. Only native letters wrap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK])
internal class SmallRoomTest {
    private val clocks = listOf(CallSample.halfGone, CallTime(waits = CallSample.halfGone.runs))
    private val long = "My key is inside, on its hook. ".repeat(MANY).take(LONG)
    private val errand = CallErrand(long, "TAPE") { }

    /** He is asked about her last words, so they are there. What a finger needs is whole, or he can move the list it is in. */
    @Test
    fun whateverIsAskedOfHimHerWordsAndEveryKeyAreThere() {
        val many = List(MANY) { OptionView(it, long.take(OPTION + it), tried = false) }
        val asked =
            with(CallSample) {
                listOf(waits.copy(turn = Turn.Say(ROW, long)), asks, asks.copy(turn = Turn.Choose(ROW, many)), wants, sends)
            }
        for (talk in asked.flatMap { talk -> clocks.map { talk.copy(answerIn = it) } }) {
            everywhere(talk) { says ->
                val hers = nodes().single { it.words == talk.words.last().text }
                assertTrue(hers.boundsInRoot.height >= HER_LINE, "$says: her words ${hers.boundsInRoot}")
                assertTrue(keys(says).any { it.words == "End" && !it.moves() })
            }
        }
    }

    /** The question of a tool: a line of it is in sight, and the button that takes him there never moves. */
    @Test
    fun theWayToWhatSheAsksAboutIsNeverCut() {
        for (clock in clocks) {
            everywhere(CallSample.sends.copy(answerIn = clock)) { says ->
                val button = keys(says).single { it.words == "TAPE" }
                assertTrue(!button.moves(), says)
                val pass = keys(says).filter { it.words == "Let it pass" }
                assertEquals(clock.waits != null, pass.isNotEmpty(), says)
                val end = keys(says).single { it.words == "End" }.boundsInRoot
                assertTrue(button.boundsInRoot.bottom <= end.top, "$says: ${button.boundsInRoot} over $end")
            }
        }
    }

    private fun everywhere(
        talk: Talk,
        check: CallPhone.(String) -> Unit,
    ) {
        for (letters in LETTERS) {
            for (height in HEIGHTS) {
                val hand = TalkHand({}) { _, _ -> }
                onPhone({ smallRoom(letters, height) { sampleTalk(talk, hand, errand = errand) } }) {
                    check("${talk.turn}, clock ${talk.answerIn.runs != null}, $letters in $height")
                }
            }
        }
    }

    /** Every key is as high as a finger, whole and on the screen, or the list it is in can be moved. No two lie over each other. */
    private fun CallPhone.keys(says: String): List<SemanticsNode> {
        val keys = nodes().filter { it.press != null }
        for (key in keys) {
            val seen = key.boundsInRoot.height
            assertTrue(key.size.height >= FINGER, "$says: ${key.words} is ${key.size}")
            assertTrue(key.moves() || seen >= FINGER && seen >= key.size.height - PIXEL, "$says: ${key.words} at ${key.boundsInRoot}")
        }
        val still = keys.filterNot { it.moves() }
        for ((at, one) in still.withIndex()) {
            for (other in still.drop(at.inc())) {
                val both = one.boundsInRoot.intersect(other.boundsInRoot)
                assertTrue(both.width <= PIXEL || both.height <= PIXEL, "$says: ${one.words} and ${other.words} at $both")
            }
        }
        return keys
    }

    private fun SemanticsNode.moves() =
        generateSequence(this) { it.parent }.any { SemanticsProperties.VerticalScrollAxisRange in it.config }

    @Composable
    private fun smallRoom(
        letters: Float,
        height: Int,
        content: @Composable () -> Unit,
    ) = CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, letters)) {
        Box(Modifier.size(WIDTH.dp, height.dp)) { content() }
    }

    private companion object {
        val LETTERS = listOf(1.5f, 2f)

        /** The whole of it, and what a bar at the top and three keys at the bottom leave. */
        val HEIGHTS = listOf(568, 496)
        const val WIDTH = 360
        const val FINGER = 48
        const val PIXEL = 1f
        const val HER_LINE = 50f
        const val ROW = 30
        const val MANY = 6
        const val LONG = 160
        const val OPTION = 40
    }
}
