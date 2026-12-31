package studio.app.walk

import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.robolectric.annotation.Config
import studio.app.labels
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The last seconds of an evening on the smallest phone: what was said last comes before his eyes by itself, whole, and can
 * be heard; a finger still moves the chat and finds the way back. Nothing else answers, and the evening ends as it always does.
 */
@Suppress("MagicNumber") // Letters, frames and heights, written where they are read.
@Config(application = LastLinesTest.App::class, qualifiers = "w360dp-h568dp-mdpi")
internal class LastLinesTest : WalkCase() {
    /** The room of phase 68 ends in a chat that is longer than any phone. */
    internal open class App : WalkApp(TitleId("p68")) {
        protected open fun last(pack: EpisodePack): EpisodePack = pack

        override fun source(): PackSource {
            val packs = super.source()
            return object : PackSource by packs {
                override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = packs.episode(key).map(::last)
            }
        }
    }

    /** The other one says three sentences at the end, and then something happens in the house. */
    internal class LongApp : App() {
        override fun last(pack: EpisodePack): EpisodePack = pack.longer()
    }

    /** He plays to the end, and [look] is called once in the last seconds, half a second after they began. */
    private fun atTheEnd(
        held: HeldPhone,
        told: (EpisodePack) -> EpisodePack = { it },
        look: (WalkStage) -> Unit,
    ) = stage(held) { stage ->
        stage.enter()
        val best = stage.title.evening(1)
        val plan = WalkPlan.of(stage.title.pack, told(best.pack), Road.Best, best.before)
        var frames = 0

        fun lastSeconds() = stage.player.state.run { view.ended && director.ending == null }
        val eyes =
            object : Glass by stage.glass {
                override fun pause(ms: Long) {
                    if (stage.player.state.committedInputs < plan.beats.size) return stage.glass.pause(ms)
                    repeat((ms / FRAME).toInt()) {
                        stage.glass.pause(FRAME)
                        if (!lastSeconds() || ++frames != HALF_A_SECOND) return@repeat
                        stage.glass.picture("last seconds")
                        look(stage)
                    }
                }
            }
        Walk(eyes, stage.words) { stage.player.session }.play(plan)
        assertTrue(frames >= HALF_A_SECOND, "Nobody has seen the last seconds")
        assertEquals(SessionStatus.EPISODE_ENDED, stage.player.state.status)
    }

    /** A bubble says its words as one description, a line of the story as text. */
    private fun WalkStage.row(words: String): SemanticsNode? =
        player.nodes().lastOrNull { node -> node.labels().any { words in it } }

    /** Every line of it stands on the glass, and nothing cuts it off. */
    private fun SemanticsNode?.whole(): Boolean = this != null && boundsInWindow.height > size.height - 1

    private fun theLastWordsStandThere(letters: Float) =
        atTheEnd(HeldPhone("letters $letters", letters = letters)) { stage ->
            val row = stage.row(LAST)
            assertTrue(row.whole(), "Of the last message there is ${row?.boundsInWindow} of ${row?.size}")
        }

    @Test fun `the last message comes by itself`() = theLastWordsStandThere(1f)

    @Test fun `with large letters`() = theLastWordsStandThere(1.5f)

    @Test fun `with the largest letters`() = theLastWordsStandThere(2f)

    @Test fun `he goes back to read and the button leads to the last message again`() =
        atTheEnd(HeldPhone("goes back", letters = 1.5f)) { stage ->
            stage.finger.stroke(200f, 420f)
            assertTrue(!stage.row(LAST).whole(), "The chat has not moved")
            val glass = stage.finger
            val button = stage.words.text(studio.script.model.LexKeys.CHAT_LATEST)
            glass.press(glass.await(button) { shown.firstOrNull { it.tells(button) && Can.PRESS in it.can } })
            repeat(40) { glass.pause(FRAME) }
            assertTrue(stage.row(LAST).whole(), "The button leads nowhere")
        }

    @Test fun `by its names everything still can be pressed and the evening ends all the same`() =
        atTheEnd(HeldPhone("by names", spoken = true)) { stage ->
            val rows = stage.player.state.view.revealed
            assertTrue(stage.glass.shown.any { it.tells(LAST) }, "Nobody hears the last message")
            for (name in stage.glass.shown
                .filter { Can.PRESS in it.can }
                .map { it.words }) {
                val thing = stage.glass.shown.firstOrNull { it.words == name && Can.PRESS in it.can } ?: continue
                try {
                    stage.finger.click(thing)
                } catch (_: Lost) {
                    continue
                }
            }
            assertEquals(rows, stage.player.state.view.revealed)
        }

    private fun theLongOneCanBeRead(letters: Float) =
        atTheEnd(HeldPhone("long, letters $letters", letters = letters), { it.longer() }) { stage ->
            assertTrue(stage.row(AFTER).whole(), "What happens after the last message is not there")
            val row = checkNotNull(stage.row(LONG))
            if (row.whole()) return@atTheEnd
            val bottom = row.boundsInWindow.bottom
            assertTrue(row.positionInWindow.y + row.size.height <= bottom + 1, "Its last line is cut off")
            var strokes = 0
            while (checkNotNull(stage.row(LONG)).run { boundsInWindow.top > positionInWindow.y + 1 } && strokes++ < 6) {
                stage.finger.stroke(180f, 400f)
            }
            val top = checkNotNull(stage.row(LONG))
            assertTrue(top.boundsInWindow.top <= top.positionInWindow.y + 1, "Its first line cannot be reached")
        }

    @Test
    @Config(application = LongApp::class)
    fun `a long last message and the line after it`() = theLongOneCanBeRead(1.5f)

    @Test
    @Config(application = LongApp::class)
    fun `a long last message with the largest letters`() = theLongOneCanBeRead(2f)

    private companion object {
        fun EpisodePack.longer(): EpisodePack {
            val at = ops.indexOfLast { it is Op.Say }
            val say = (ops[at] as Op.Say).copy(from = ContactId("rae"), body = Body.Text(LONG))
            val told = ops.take(at) + say + Op.Narrate(listOf(AFTER), say.at) + ops.drop(at.inc())
            return EpisodePack(header, told, interactions, pages, pins, places, assets, direction, infoPages, tables)
                .withHashes()
        }

        const val HALF_A_SECOND = 32
        const val LAST = "It never left this room."
        const val AFTER = "The light in the loft goes out."
        const val LONG =
            "It never left this room. I have looked behind every shelf and under the stairs, and the dust lies as it " +
                "always did. Whoever wrote that list has never stood where you are standing now."
    }
}
