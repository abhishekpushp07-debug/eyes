package studio.engine.session

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFixture
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.vm.Input
import studio.engine.vm.hasText
import studio.engine.vm.messageRow
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every tool with a table keeps its things in the same place. */
@Suppress("MagicNumber") // Minutes of the story.
class LaidThingsTest {
    private val chain = listOf(RECEIPT, Nothing, Nothing, KEY)

    /** A tool that stays open, and a card that is asked beside it. */
    private fun twoQuestions(pack: EpisodePack): EpisodePack {
        val yes = listOf(OptionDef("Yes"))
        val second = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "And you?", null, yes)
        val at = pack.ops.indexOfFirst { it is Op.Ask }.inc()
        val ops = pack.ops.take(at) + Op.Ask(SECOND) + pack.ops.drop(at)
        return EpisodePack(pack.header, ops, pack.interactions + second, pins = pack.pins, direction = pack.direction)
    }

    @Test
    fun twoOpenQuestionsKeepTheirTablesApartAndAHoleStaysAHole() {
        val case = CaseFixture(listOf(option("Yes", leg(KEY))), resolve = Resolution.OPTIONAL, change = ::twoQuestions)
        case.open().use { time ->
            val session = time.director
            val lay = { question: Int, things: List<Target> ->
                session.intent(Intent.Lay(session.state.value.playback, question, things.toPersistentList()))
                time.advanceUntilIdle()
            }
            val asked = session.state.value
            assertEquals(listOf(SECOND, FIRST), listOf(asked.interaction, asked.window).map { it?.index })
            lay(FIRST, listOf(PHOTO))
            lay(SECOND, chain)
            lay(FIRST, chain + LINE)
            val now = session.state.value
            assertEquals(chain, now.laid(SECOND))
            assertEquals(chain, now.laid(FIRST).dropLast(1), "an empty place stays where it is")
            val line = now.laid(FIRST).last()
            assertEquals(LINE.thread, line.messageRow()?.first)
            val read = listOf(FIRST, SECOND).map(now::wordsOf)
            assertEquals(listOf(words(listOf(LINE)), null), read, "each table has the words that he read on it")
            val kept = now.viewState.player.laid
            assertTrue(kept.none { it.hasText() }, "a save holds no line of the story")

            session.intent(Intent.Play(Input.Choose(SECOND, FIRST)))
            time.advanceUntilIdle()
            val after = session.state.value
            assertTrue(after.laid(SECOND).isEmpty(), "it is answered")
            assertEquals(chain, after.laid(FIRST).dropLast(1), "the other one is still open")
            lay(SECOND, chain)
            session.intent(Intent.Lay(after.playback.inc(), FIRST, persistentListOf()))
            time.advanceUntilIdle()
            assertEquals(after.viewState.player.laid, session.state.value.viewState.player.laid)
        }
    }

    private companion object {
        const val SECOND = 1
    }
}
