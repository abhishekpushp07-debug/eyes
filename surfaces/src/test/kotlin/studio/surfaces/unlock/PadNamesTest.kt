package studio.surfaces.unlock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.LockPad
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whoever cannot see the shine of fingers hears it at the key it lies on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Keys and dots by their numbers.
internal class PadNamesTest {
    private val frames = ViewFrames()
    private val marks = listOf(1, 4, 4)

    @Test
    fun `every key can be pressed and says its mark`() {
        val clean = listOf("0", "2", "3", "5", "6", "7", "8", "9")
        assertEquals((clean + "1, with a mark" + "4, with a heavy mark").sorted(), pressable(LockPad.Kind.DIGITS))
    }

    @Test
    fun `every dot can be pressed without a gesture and says its mark`() {
        val dots = pressable(LockPad.Kind.PATTERN)
        assertEquals(9, dots.size)
        assertEquals(listOf("Dot 1, with a mark"), dots.filter { "1" in it })
        assertEquals(listOf("Dot 2"), dots.filter { "2" in it })
    }

    /** His own pattern, for whoever cannot see the line. */
    @Test
    fun `a dot that belongs to the drawing says so`() {
        val names = mutableListOf<String>()
        shown(LockPad.Kind.PATTERN, listOf(1, 2)) { node ->
            if (node.config.getOrNull(SemanticsProperties.Selected) == true) names += node.names()
        }
        assertEquals(listOf("Dot 1, with a mark", "Dot 2"), names)
    }

    /** How far he is and what became of his try come to the ear by themselves, without a search for them. */
    @Test
    fun `the count and the price speak when they change`() {
        val said = mutableListOf<String>()
        shown(LockPad.Kind.DIGITS, listOf(1)) { node ->
            if (SemanticsProperties.LiveRegion in node.config) said += node.names()
        }
        assertEquals(listOf("1 of 4", "A wrong code takes 2 min"), said)
    }

    private fun pressable(kind: LockPad.Kind): List<String> {
        val names = mutableListOf<String>()
        shown(kind) { if (SemanticsActions.OnClick in it.config) names += it.names(written = false) }
        return names.sorted()
    }

    private fun SemanticsNode.names(written: Boolean = true) =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .filter { written }
                .map { it.text }

    private fun shown(
        kind: LockPad.Kind,
        keys: List<Int> = emptyList(),
        look: (SemanticsNode) -> Unit,
    ) {
        val pattern = kind == LockPad.Kind.PATTERN
        val state = keys.fold(PadState(pattern, if (pattern) LockPad.SHORTEST else 4), PadState::press)
        val face = PadFace(LockPad(kind, 4, marks), minutes = 2)
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        Box(Modifier.fillMaxSize()) { unlockPad(face, state, {}, {}, Modifier.fillMaxSize()) }
                    }
                }
            }
            frames.advance(64)
            val root = view.getChildAt(0) as RootForTest
            root.measureAndLayoutForTest()
            root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).forEach(look)
        }
    }
}
