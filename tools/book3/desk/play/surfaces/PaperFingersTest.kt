package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** The paper tools under real fingers. On the desk only: the repository's own helper has no pointer. */
class PaperFingersTest {
    private val sent = mutableListOf<Target>()

    @Test
    fun oneFingerBringsTheTrueHalfHomeAndTheStrangerStaysOutside() {
        for ((name, meets) in listOf("Half from the coat" to true, "Half from the bin" to false)) play(PaperSample.torn) {
            tap(find(name).last())
            assertFalse(says("Use this piece"))
            // Straight up against the held piece: it lies there, a little beside its place, and light comes through.
            push(name, Offset(0f, -160f))
            assertTrue(says("Use this piece"))
            assertTrue(light(name), "Light shows" in light(name))
            // Down a little, to the side, and up again, with a finger that shakes.
            push(name, Offset(-22f, 24f))
            push(name, Offset(3f, -40f))
            assertEquals("$name: ${light(name)}", meets, "The edges meet" in light(name))
            assertTrue(says("Use this piece"))
        }
    }

    @Test
    fun twoFingersTurnThePieceAndASmallPushTakesItAwayAgain() = play(PaperSample.torn) {
        tap(find("Half from the coat").last())
        pick("Lay it against the tear")
        advance(500)
        assertTrue(says("Use this piece"))
        val at = piece("Half from the coat").boundsInRoot.center
        fingers {
            down(0, at + Offset(-60f, 40f)); down(1, at + Offset(60f, 40f))
            repeat(12) { updatePointerBy(0, Offset(0f, 10f)); updatePointerBy(1, Offset(0f, 16f)); move() }
            up(0); up(1)
        }
        advance(500)
        assertFalse(says("Use this piece"))
    }

    @Test
    fun aTapOnTheCreaseFoldsTheLetter() = play(PaperSample.folded) {
        val letter = find("Letter").first().boundsInRoot
        fingers { click(Offset(letter.center.x, letter.top + letter.height / 3)) }
        advance(500)
        val folded = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }.joinToString()
        assertTrue(folded, "198" in folded)
    }

    private fun play(question: Papers.Question, game: SpokenScreen.() -> Unit) = spokenScreen(
        {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                PaperSample.desk(question) { sent += it }.paperTool()
            }
        },
        game,
    )

    private fun SpokenScreen.push(name: String, way: Offset) {
        val from = piece(name).boundsInRoot.center
        fingers {
            down(from)
            repeat(STEPS) { moveBy(way / STEPS.toFloat() + Offset(if (it % 2 == 0) 2f else -2f, 0f)) }
            up()
        }
        advance(500)
    }

    private fun SpokenScreen.light(name: String) = piece(name).config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun SpokenScreen.find(name: String) = nodes().filter { name in it.description }

    private fun SpokenScreen.piece(name: String) = find(name).maxBy { it.boundsInRoot.width }

    private fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

    private companion object { const val STEPS = 20 }

    private fun SpokenScreen.tap(node: SemanticsNode) = fingers { click(node.boundsInRoot.center) }
}
