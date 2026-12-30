package studio.app.walk

import androidx.compose.ui.geometry.Rect
import org.junit.Test
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.sim.walk.Road
import kotlin.test.assertContains
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The first evening behind glasses that each lie in one thing. The story goes on as it should, and the walk must not believe it. */
internal class LyingGlassTest : WalkCase() {
    @Test fun `a second message of the same person that is not drawn`() =
        lies("does not stand in the chat") { stage, seen ->
            val hidden = stage.repeated()
            seen.filterNot { thing -> thing.words.any { words -> hidden.any { words.startsWith(it) } } }
        }

    @Test fun `everybody's words on the other side`() =
        lies("on the side of somebody who has not said it") { _, seen ->
            val width = seen.maxOfOrNull { it.bounds.right } ?: NO_GLASS
            seen.map { with(it.bounds) { it.copy(bounds = Rect(width - right, top, width - left, bottom)) } }
        }

    @Test fun `words in the colour of their bubble`() = lies("cannot be read", ink = NO_INK) { _, seen -> seen }

    @Test fun `silence after a wrong answer that nobody has named`() =
        lies("a word about the wrong answer") { stage, seen ->
            seen.filterNot { it.says(stage.words.text(LexKeys.TOOL_MISS_DEFAULT)) }
        }

    private fun lies(
        said: String,
        ink: Float? = null,
        look: (WalkStage, List<Seen>) -> List<Seen>,
    ) = stage { stage ->
        stage.enter()
        val lying = Lying(stage.glass, ink) { look(stage, it) }
        val walk = Walk(lying, stage.words) { stage.player.session }
        val parting = runCatching { walk.play(stage.season(Road.WrongFirst).first()) }.exceptionOrNull()
        assertTrue(lying.lied, "The glass has told the truth all evening, so this proves nothing about the walk")
        assertContains(assertIs<Parting>(parting).message.orEmpty(), said)
    }

    private class Lying(
        private val glass: Glass,
        private val ink: Float?,
        private val look: (List<Seen>) -> List<Seen>,
    ) : Glass by glass {
        var lied = ink != null
            private set

        override val shown: List<Seen>
            get() {
                val truth = glass.shown
                return look(truth).also { if (it != truth) lied = true }
            }

        override fun ink(place: Rect) = ink ?: glass.ink(place)
    }

    private companion object {
        const val NO_INK = 1f
        const val NO_GLASS = 0f
        const val FIRST = 1
    }

    /** What somebody says who has said something in this chat before. */
    private fun WalkStage.repeated(): List<String> {
        val chat = player.state.director.focus as? OpContext.InThread ?: return emptyList()
        val said =
            player.state.view
                .items(chat)
                .filterIsInstance<Item.Bubble>()
        return said
            .groupBy { it.from }
            .values
            .flatMap { it.drop(FIRST) }
            .mapNotNull { (it.body as? Body.Text)?.text }
    }
}
