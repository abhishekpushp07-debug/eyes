package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.query.OptionView
import studio.ui.phone.call.CallErrand
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
                listOf(
                    waits.copy(turn = Turn.Say(ROW, long)),
                    asks,
                    asks.copy(turn = Turn.Choose(ROW, many)),
                    wants,
                    sends,
                )
            }
        for (talk in asked.flatMap { talk -> clocks.map { talk.copy(answerIn = it) } }) {
            everywhere(talk) { says ->
                val hers = nodes().single { it.words == talk.words.last().text }
                val text = assertNotNull(hers.layout, says)
                val last = text.lineCount.dec().let { text.getLineBottom(it) - text.getLineTop(it) }
                assertTrue(hers.boundsInRoot.height + PIXEL >= last, "$says: $last of ${hers.boundsInRoot}")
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

    /** He has scrolled up in her long words. What she says next comes into sight by itself. */
    @Test
    fun herNextWordsAreInSightWhereverHeReads() {
        val next = Spoken(ROW, "Are you there?", Spoken.Voice.Hers)
        var talk by mutableStateOf(CallSample.speaks.copy(words = listOf(next.copy(text = long, seq = MANY))))
        val hand = TalkHand({}) { _, _ -> }
        onPhone({ smallRoom(LARGEST, WHOLE) { sampleTalk(talk, hand) } }) {
            val words = nodes().single { it.words == long }.boundsInRoot
            slide(words.top + PIXEL, words.bottom)
            advance(A_WHILE_MS)
            val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
            assertTrue(scroll.value() > PIXEL, "He has scrolled up")
            talk = talk.copy(words = talk.words + next)
            advance(A_WHILE_MS)
            val seen = nodes().single { it.words == next.text }
            assertEquals(seen.size.height, seen.boundsInRoot.height.toInt(), "She speaks where nobody sees it")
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
                    val pane = nodes().first { SemanticsProperties.PaneTitle in it.config }.size
                    assertEquals(IntSize(WIDTH, height), pane, "This is no small phone")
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
            assertTrue(
                key.moves() || seen >= maxOf(FINGER.toFloat(), key.size.height - PIXEL),
                "$says: ${key.words} at ${key.boundsInRoot}",
            )
        }
        val still = keys.filterNot { it.moves() }
        for ((at, one) in still.withIndex()) {
            for (other in still.drop(at.inc())) {
                val both = one.boundsInRoot.intersect(other.boundsInRoot)
                assertTrue(
                    both.width <= PIXEL || both.height <= PIXEL,
                    "$says: ${one.words} and ${other.words} at $both",
                )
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
        // The first box is the whole window, whatever size it asks for.
        Box { Box(Modifier.size(WIDTH.dp, height.dp)) { content() } }
    }

    private companion object {
        const val LARGE = 1.5f
        const val LARGEST = 2f
        val LETTERS = listOf(LARGE, LARGEST)

        /** The whole of it, and what a bar at the top and three keys at the bottom leave. */
        const val WHOLE = 568
        const val LEFT = 496
        val HEIGHTS = listOf(WHOLE, LEFT)
        const val WIDTH = 360
        const val FINGER = 48
        const val PIXEL = 1f
        const val ROW = 30
        const val MANY = 6
        const val LONG = 160
        const val OPTION = 40
        const val A_WHILE_MS = 1_000L
    }
}
