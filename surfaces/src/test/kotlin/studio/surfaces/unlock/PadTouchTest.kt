package studio.surfaces.unlock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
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
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    /** The line goes with the finger. Lifted beside a dot it leaves nothing behind that points to one. */
    @Test
    fun `a lifted finger leaves only the line between the dots`() =
        shown({ patternGrid(emptyList(), state, { 0f }, ::edit, Modifier.size(300.dp)) }) {
            fun ink(at: Offset) = Color.luminance(drawn().getPixel(at.x.toInt(), at.y.toInt()))
            val paper = ink(Offset(200f, 100f))
            val hand = Hand(this)
            hand.down(dot(1))
            hand.moves(dot(2))
            hand.moves(Offset(198f, 100f))
            frames.advance(32)
            assertTrue(ink(Offset(174f, 75f)) < paper, "The line reaches the finger")
            hand.up()
            frames.advance(32)
            assertEquals(paper, ink(Offset(174f, 75f)))
            assertTrue(ink(Offset(100f, 50f)) < paper)
        }

    /** A finger that covers the key feels it instead. */
    @Test
    fun `each digit is felt once and stands in its place, and Delete takes the last one`() {
        val felt = mutableListOf<HapticSpec>()
        val face = PadFace(LockPad(LockPad.Kind.DIGITS, 4, emptyList()), minutes = 2)
        state = PadState(pattern = false, length = 4)
        shown({
            CompositionLocalProvider(LocalHapticPlayer provides { felt += it }) {
                unlockPad(face, state, ::edit, {}, Modifier.fillMaxSize())
            }
        }) {
            for (count in 1..4) {
                touch("7")
                assertEquals(count, felt.size)
                assertEquals(count, filled(count))
            }
            touch("7")
            assertEquals(4, filled(4))
            touch(words.text(P58Words.PAD_DELETE))
            assertEquals(listOf(7, 7, 7), state.keys.toList())
        }
    }

    /** Fast thumbs: the second key goes down before the glass has drawn the first. */
    @Test
    fun `two keys within one frame give two digits`() {
        val face = PadFace(LockPad(LockPad.Kind.DIGITS, 4, emptyList()), minutes = 2)
        state = PadState(pattern = false, length = 4)
        shown({ unlockPad(face, state, ::edit, {}, Modifier.fillMaxSize()) }) {
            val keys = listOf("7", "3").map { name -> nodes().single { name in it.spoken() } }
            for (key in keys) assertEquals(true, key.config[SemanticsActions.OnClick].action?.invoke())
            assertEquals(listOf(7, 3), state.keys.toList())
        }
    }

    /** A stroke has no key, so each dot that it takes beats once under the finger. */
    @Test
    fun `each dot of a stroke is felt once`() {
        val felt = mutableListOf<HapticSpec>()
        shown({
            CompositionLocalProvider(LocalHapticPlayer provides { felt += it }) {
                val face = PadFace(LockPad(LockPad.Kind.PATTERN, LockPad.SHORTEST, emptyList()), minutes = 2)
                unlockPad(face, state, ::edit, {}, Modifier.size(300.dp, 560.dp))
            }
        }) {
            val dots = (1..3).map { dot -> nodes().single { "Dot $dot" in it.spoken() }.boundsInRoot.center }
            Hand(this).run {
                down(dots.first())
                dots.drop(1).forEach { moves(it) }
                up()
            }
            assertEquals(listOf(1, 2, 3), state.keys.toList())
            assertEquals(3, felt.size)
        }
    }

    @Test
    fun `a pattern that is too short is told so, and Clear takes all of it`() {
        val face = PadFace(LockPad(LockPad.Kind.PATTERN, LockPad.SHORTEST, emptyList()), minutes = 2)
        shown({ unlockPad(face, state, ::edit, {}, Modifier.fillMaxSize()) }) {
            state = listOf(1, 2, 3).fold(state, PadState::press)
            frames.advance(32)
            assertEquals(true, attempt()())
            frames.advance(32)
            assertEquals(1, named(P58Words.PAD_DOTS).size)
            state = listOf(1, 2, 3).fold(state, PadState::press)
            frames.advance(32)
            touch(words.text(P58Words.PAD_CLEAR))
            assertEquals(emptyList(), state.keys.toList())
        }
    }

    private fun View.drawn() = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    /** How many of the four places above the keys are dark. [count] of them is what a reader hears. */
    private fun ComposeView.filled(count: Int): Int {
        val said = words.text(P58Words.PAD_ENTERED, "count" to "$count", "length" to "4")
        val row = nodes().single { said in it.spoken() }.boundsInRoot
        val dots = drawn().run { (0..3).map { getPixel((row.left + 7 + 26 * it).toInt(), row.center.y.toInt()) } }
        return dots.count { Color.luminance(it) < 0.3f }
    }

    /** With a finger. What a screen reader does with a key gives no beat of its own. */
    private fun ComposeView.touch(name: String) {
        val key = nodes().single { SemanticsActions.OnClick in it.config && name in it.spoken() }
        Hand(this).run {
            down(key.boundsInRoot.center)
            frames.advance(32)
            up()
        }
        frames.advance(200)
    }

    private fun SemanticsNode.spoken() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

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
        return nodes()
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
            StudioTheme(dark = false, reduceMotion = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words) {
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { page() }
                }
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
}
