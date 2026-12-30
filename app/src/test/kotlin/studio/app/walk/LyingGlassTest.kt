package studio.app.walk

import androidx.compose.ui.geometry.Rect
import org.junit.Test
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.sim.walk.Road
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

/** The first evening behind glasses that each lie in one thing. The story goes on as it should, and the walk must not believe it. */
internal class LyingGlassTest : WalkCase() {
    @Test fun `a second message of the same person that is not drawn`() =
        lies("does not stand in the chat") { stage ->
            val hidden = stage.repeated()
            glass.shown.filterNot { thing -> hidden.any(thing::says) }
        }

    @Test fun `everybody's words on the other side`() =
        lies("on the side of somebody who has not said it") {
            val seen = glass.shown
            val width = seen.maxOf { it.bounds.right }
            seen.map { with(it.bounds) { it.copy(bounds = Rect(width - right, top, width - left, bottom)) } }
        }

    @Test fun `words in the colour of their bubble`() = lies("cannot be read", ink = NO_INK) { glass.shown }

    @Test fun `silence after a wrong answer that nobody has named`() =
        lies("a word about the wrong answer") { stage ->
            glass.shown.filterNot { it.says(stage.words.text(LexKeys.TOOL_MISS_DEFAULT)) }
        }

    private fun lies(
        said: String,
        ink: Float? = null,
        look: Lying.(WalkStage) -> List<Seen>,
    ) = stage { stage ->
        stage.enter()
        val lying = Lying(stage.glass, ink) { look(stage) }
        val walk = Walk(lying, stage.words) { stage.player.session }
        val parting = assertFailsWith<Parting> { walk.play(stage.season(Road.WrongFirst).first()) }
        assertContains(parting.message.orEmpty(), said)
    }

    private class Lying(
        val glass: Glass,
        private val ink: Float?,
        private val look: Lying.() -> List<Seen>,
    ) : Glass by glass {
        override val shown get() = look()

        override fun ink(place: Rect) = ink ?: glass.ink(place)
    }

    private companion object {
        const val NO_INK = 1f
    }

    /** What somebody says directly after another message of his. */
    private fun WalkStage.repeated(): List<String> {
        val chat = player.state.director.focus as? OpContext.InThread ?: return emptyList()
        return player.state.view
            .items(chat)
            .zipWithNext { first, next ->
                val again = first is Item.Bubble && next is Item.Bubble && first.from == next.from
                ((next as? Item.Bubble)?.body as? Body.Text)?.text.takeIf { again }
            }.filterNotNull()
    }
}
