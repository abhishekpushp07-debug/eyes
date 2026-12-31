package studio.surfaces.unlock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.story.LockPad
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The pad on a small glass in large letters, and the lamp that passes over it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber", "LongParameterList") // Sizes in dp, moments in milliseconds, and what each page is shown with.
internal class PadGlassTest {
    private val frames = ViewFrames()

    /** In the app the tape leaves 497 dp of a glass of 360 x 568 in letters of twice their size, and the bars take up to 72. */
    @Test
    fun `every key keeps the size of a finger on the smallest glass with the largest letters`() {
        for (language in listOf("en", "hi", "hi-Latn")) {
            for (kind in LockPad.Kind.entries) {
                val all = mutableMapOf<String, Rect>()
                shown(kind, letters = 2f, language, still = true) { view ->
                    frames.advance(64)
                    for (node in view.pressable()) all[node.first] = node.second
                }
                assertEquals(if (kind == LockPad.Kind.DIGITS) 12 else 11, all.size, "$all")
                val small = all.filterValues { it.width < 48f || it.height < 48f || it.bottom > HEIGHT || it.top < 0f }
                assertEquals(emptyMap(), small, "$language $kind")
            }
        }
    }

    /** A language that needs twice the room of ours. Then the pad is pulled up, no word is cut and no key gets smaller. */
    @Test
    fun `words twice as long as ours stand whole, and all of the pad is reached`() {
        for (language in listOf("en", "hi", "hi-Latn")) {
            val words = Lexicon(Words.of(language).snapshot().mapValues { (_, word) -> "$word $word" })
            for (kind in LockPad.Kind.entries) {
                shown(kind, letters = 2f, language, still = true, words) { view ->
                    frames.advance(64)
                    val all = view.nodes().filter { SemanticsActions.OnClick in it.config }
                    val small = all.filter { it.size.width < 48 || it.size.height < 48 }
                    assertEquals(emptyList(), small.map { it.said() to it.size }, "$language $kind")
                    assertEquals(emptyList(), view.cut(), "$language $kind")
                    val foot = all.maxOf { it.positionInRoot.y + it.size.height }
                    if (foot > HEIGHT) view.pull()
                    assertTrue(view.foot() <= HEIGHT, "$language $kind ends at ${view.foot()}, it was $foot")
                }
            }
        }
    }

    /** On a glass that holds only half of it, the finger brings the button that tries the code. */
    @Test
    fun `a pad that does not fit is pulled up to its last button`() =
        shown(LockPad.Kind.DIGITS, letters = 2f, "hi", still = true, height = 300) { view ->
            frames.advance(64)
            assertTrue(view.foot() > 300)
            view.pull()
            assertTrue(view.foot() <= 300, "${view.foot()}")
        }

    /** Whoever wants no motion sees the marks at once and at rest. For all others a light passes over them once. */
    @Test
    fun `the lamp passes over the glass, and without motion it has passed already`() {
        val still = marks(still = true)
        assertEquals(1, still.distinct().size, "$still")
        val lit = marks(still = false)
        assertNotEquals(lit.last(), lit.min(), "$lit")
        assertEquals(still.last(), lit.last())
        assertTrue(still.last() < 0.9f, "The mark stays to be seen")
    }

    /** How light the key 1 is, from the first frame to the last. Its mark is dark. */
    private fun marks(still: Boolean): List<Float> {
        val seen = mutableListOf<Float>()
        shown(LockPad.Kind.DIGITS, letters = 1f, "en", still) { view ->
            repeat(30) {
                frames.advance(64)
                val key = view.pressable().first { it.first.startsWith("1") }.second
                val sheet = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(sheet))
                seen += Color.luminance(sheet.getPixel(key.center.x.toInt() + 12, key.center.y.toInt()))
            }
        }
        return seen
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun ComposeView.pressable(): List<Pair<String, Rect>> =
        nodes().filter { SemanticsActions.OnClick in it.config }.map { it.said() to it.boundsInRoot }

    private fun SemanticsNode.said(): String {
        val said = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        val text = config.getOrNull(SemanticsProperties.Text).orEmpty()
        return (said + text.map { it.text }).joinToString()
    }

    /** Where the lowest button ends. */
    private fun ComposeView.foot(): Float =
        nodes().filter { SemanticsActions.OnClick in it.config }.maxOf { it.positionInRoot.y + it.size.height }

    /** Beside the keys, as far as it goes. */
    private fun ComposeView.pull() {
        Hand(this).run {
            down(Offset(12f, 280f))
            moves(Offset(12f, 10f))
            up()
        }
        frames.advance(900)
    }

    /** What has no line left for its last words. */
    private fun ComposeView.cut(): List<String> =
        nodes().flatMap { node ->
            val laid = mutableListOf<TextLayoutResult>()
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            val _ = read?.action?.invoke(laid)
            laid
                .filter {
                    it.getLineEnd(
                        it.lineCount.dec(),
                    ) < it.layoutInput.text.length
                }.map { it.layoutInput.text.text }
        }

    private fun shown(
        kind: LockPad.Kind,
        letters: Float,
        language: String,
        still: Boolean,
        words: Lexicon = Words.of(language),
        height: Int = HEIGHT,
        look: (ComposeView) -> Unit,
    ) {
        val pattern = kind == LockPad.Kind.PATTERN
        val state = PadState(pattern, if (pattern) LockPad.SHORTEST else 6)
        val face = PadFace(LockPad(kind, 6, listOf(1, 4)), minutes = 10)
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = false, reduceMotion = still) {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides words,
                        LocalDensity provides Density(1f, letters),
                    ) {
                        Box { unlockPad(face, state, {}, {}, Modifier.fillMaxWidth().height(height.dp)) }
                    }
                }
            }
            look(view)
        }
    }

    private companion object {
        const val HEIGHT = 425
    }
}
