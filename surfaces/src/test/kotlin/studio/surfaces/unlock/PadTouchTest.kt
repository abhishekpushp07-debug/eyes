package studio.surfaces.unlock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.LockPad
import studio.script.model.words.P58Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals

/** Real fingers on the glass. The grid is 300 px wide, so a dot lies in the middle of each 100. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Dots of a grid and places on it.
internal class PadTouchTest {
    private val frames = ViewFrames()
    private val words = Words.of("hi-Latn")
    private var state by mutableStateOf(PadState(pattern = true, length = LockPad.SHORTEST))

    @Test
    fun `a second finger neither draws nor breaks the stroke of the first`() =
        shown({ patternGrid(emptyList(), state, { 0f }, ::edit, Modifier.size(300.dp)) }) {
            val hand = Hand(this)
            hand.down(dot(1))
            hand.moves(dot(2))
            hand.second(dot(9), MotionEvent.ACTION_POINTER_DOWN)
            hand.moves(dot(3), other = dot(8))
            hand.second(dot(7), MotionEvent.ACTION_POINTER_UP)
            hand.moves(dot(6))
            hand.up()
            assertEquals(listOf(1, 2, 3, 6), state.keys)
        }

    @Test
    fun `a stroke starts a new drawing and single touches go on with it`() =
        shown({ patternGrid(emptyList(), state, { 0f }, ::edit, Modifier.size(300.dp)) }) {
            val hand = Hand(this)
            for (path in listOf(listOf(7, 8), listOf(1, 2))) {
                hand.down(dot(path.first()))
                hand.moves(dot(path.last()))
                hand.up()
            }
            hand.down(dot(5))
            hand.up()
            assertEquals(listOf(1, 2, 5), state.keys)
        }

    @Test
    fun `two quick taps on Try pay once for one mistake`() {
        val sent = mutableListOf<String>()
        val face = PadFace(LockPad(LockPad.Kind.DIGITS, 4, emptyList()), minutes = 2)
        state = listOf(1, 2, 3, 4).fold(PadState(pattern = false, length = 4), PadState::press)
        val verdict = { code: String ->
            sent += code
            state = state.refuse(code)
        }
        shown({ unlockPad(face, state, ::edit, verdict, Modifier.fillMaxSize()) }) {
            val tap = attempt()
            repeat(2) { assertEquals(true, tap()) }
            assertEquals(listOf("1234"), sent)
        }
    }

    @Test
    fun `a code that failed before says so, empties the pad and is not paid again`() {
        val sent = mutableListOf<String>()
        val face = PadFace(LockPad(LockPad.Kind.DIGITS, 4, emptyList()), minutes = 2)
        state = listOf(1, 2, 3, 4).fold(PadState(pattern = false, length = 4), PadState::press).knowing(setOf("1234"))
        shown({ unlockPad(face, state, ::edit, sent::add, Modifier.fillMaxSize()) }) {
            assertEquals(true, attempt()())
            frames.advance(64)
            assertEquals(emptyList(), sent)
            assertEquals(emptyList(), state.keys.toList())
            assertEquals(1, named(P58Words.PAD_KNOWN).size)
            assertEquals(0, named(P58Words.PAD_PRICE).size)
        }
    }

    /** What the button Try does now. A quick hand presses the same one twice. */
    private fun ComposeView.attempt(): () -> Boolean =
        checkNotNull(
            named(P58Words.PAD_TRY)
                .single { SemanticsActions.OnClick in it.config }
                .config[SemanticsActions.OnClick]
                .action,
        )

    /** Things that begin with these words, up to a number in them. */
    private fun ComposeView.named(key: String): List<SemanticsNode> {
        val name = words.text(key).substringBefore('{')
        return (getChildAt(0) as RootForTest)
            .semanticsOwner
            .getAllSemanticsNodes(mergingEnabled = true)
            .filter { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { name in it.text } == true }
    }

    private fun edit(step: (PadState) -> PadState) {
        state = step(state)
    }

    private fun shown(
        page: @Composable () -> Unit,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words) { Box(Modifier.fillMaxSize()) { page() } }
            }
        }
        frames.advance(64)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        view.play()
    }

    private fun dot(number: Int) =
        PadState.cell(number).let { (row, column) ->
            Offset(
                column * 100f + 50f,
                row * 100f + 50f,
            )
        }

    private class Hand(
        private val glass: ComposeView,
    ) {
        private val start = SystemClock.uptimeMillis()
        private var step = 0
        private var first = Offset.Zero
        private var second: Offset? = null

        fun down(at: Offset) = touch(MotionEvent.ACTION_DOWN) { first = at }

        fun up() = touch(MotionEvent.ACTION_UP) {}

        fun moves(
            to: Offset,
            other: Offset? = second,
        ) {
            val from = first
            for (part in 1..4) {
                touch(MotionEvent.ACTION_MOVE) {
                    first = from + (to - from) * (part / 4f)
                    second = other
                }
            }
        }

        fun second(
            at: Offset,
            action: Int,
        ) {
            touch(action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)) { second = at }
            if (action == MotionEvent.ACTION_POINTER_UP) second = null
        }

        private fun touch(
            action: Int,
            change: () -> Unit,
        ) {
            change()
            val at = listOfNotNull(first, second)
            val event =
                MotionEvent.obtain(
                    start,
                    start + 16L * step++,
                    action,
                    at.size,
                    Array(at.size) { index -> MotionEvent.PointerProperties().apply { id = index } },
                    Array(at.size) { index ->
                        MotionEvent.PointerCoords().apply {
                            x = at[index].x
                            y = at[index].y
                            pressure = 1f
                        }
                    },
                    0,
                    0,
                    1f,
                    1f,
                    0,
                    0,
                    0,
                    0,
                )
            try {
                glass.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
    }
}
