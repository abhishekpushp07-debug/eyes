package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.LONG
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.query.CaseFixture.Companion.said
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.hasText
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The papers of a case before he has said a word. */
class KeptTableTest {
    private val claims = mapOf("came" to "He came back", "stayed" to "He never left")
    private val right = option("He came back", said("came", Grounds(listOf(leg(KEY), leg(RECEIPT)))))
    private val case = CaseFixture(listOf(right), claims)
    private val came = ClaimId("came")

    private fun TitleSession.keep(
        sentence: ClaimId?,
        vararg papers: Target,
        ask: Int = FIRST,
        playback: Long = state.value.playback,
    ) = Cases.keep(this, playback, ask, Cases.Table(sentence, persistentListOf(*papers)))

    private fun TitleSession.laid() = state.value.viewState.player.laid

    private fun TitleSession.table() = Cases.refused(this, state.value)

    @Test
    fun whatLiesThereComesBackFromTheSaveInItsOrder() {
        val rig = case.saved()
        rig.use {
            val first = case.reopen(rig)
            assertNull(first.table())
            first.keep(came, RECEIPT, LINE, KEY)
            rig.time.advance(LONG)
            assertTrue(first.laid().none { it.hasText() }, "a save holds no line of the story")
            rig.close(first)
            val again = case.reopen(rig)
            val table = again.table()
            assertEquals(came, table?.sentence)
            val papers = table?.papers?.map { (it as? Target.Message)?.fragment ?: it }
            assertEquals(listOf(RECEIPT, LINE.fragment, KEY), papers)
            again.keep(null)
            rig.time.advance(LONG)
            assertEquals(Cases.Table(null, persistentListOf()), again.table(), "he took everything away")
        }
    }

    @Test
    fun anAnsweredCaseLeavesNothingAndNoOtherQuestionIsKept() {
        case.open().use { time ->
            val session = time.director
            session.keep(came, KEY, ask = FIRST.inc())
            val playback = session.state.value.playback
            session.keep(came, KEY, playback = playback.inc())
            time.advanceUntilIdle()
            assertTrue(session.laid().isEmpty())
            session.keep(came, KEY, RECEIPT)
            session.keep(came, KEY, PHOTO)
            time.advanceUntilIdle()
            assertEquals<List<Target>?>(listOf(KEY, PHOTO), session.table()?.papers)
            var weak: Cases.Weak? = null
            assertTrue(Cases.lay(session, session.state.value, came, listOf(KEY, PHOTO)) { weak = it })
            time.advanceUntilIdle()
            assertNotNull(weak)
            assertEquals<List<Target>?>(listOf(KEY, PHOTO), session.table()?.papers, "a refusal clears nothing")
            assertTrue(Cases.lay(session, session.state.value, came, listOf(KEY, RECEIPT)) {})
            time.advanceUntilIdle()
            assertNull(session.state.value.interaction)
            assertTrue(session.laid().isEmpty())
        }
    }

    /** Nell takes her words back while his paper lies there. What he kept stands with the words of then, on the table too. */
    @Test
    fun aKeptMessageComesBackWithTheWordsThatHeLaid() {
        for (kind in listOf(Edit.EDITED, Edit.DELETED)) {
            val sold = option("He came back", Grounds(listOf(leg(LINE))))
            CaseFixture(listOf(sold), change = { it.taken(kind) }).open().use { time ->
                val session = time.director
                session.intent(Intent.Play(Input.SavePin(LINE.thread, 1)))
                time.advanceUntilIdle()
                val papers = assertNotNull(Cases.board(session.state.value)).papers.map { it.target }
                val his = papers.single { (it as? Target.Message)?.fragment == LINE.fragment }
                session.keep(null, his)
                time.advanceUntilIdle()
                val back = session.table()?.papers.orEmpty()
                assertEquals<List<Target>>(listOf(his), back, kind)
                assertTrue(Cases.lay(session, session.state.value, null, back) {}, kind)
                time.advanceUntilIdle()
                assertNull(session.state.value.interaction, "$kind: he laid the right one")
            }
        }
    }

    /** The second line of the evening changes the first one. */
    private fun EpisodePack.taken(kind: String): EpisodePack {
        val words = if (kind == Edit.EDITED) mapOf(Edit.WORDS to "The kiosk sold it at noon") else emptyMap()
        val lines = listOf(2, 1).map { StoryLine(header.season, header.episode, it) }
        val table = EditTable.TABLE.run { mapOf(name to encode(EditTable(listOf(Edit(lines[0], lines[1]))))) }
        val changed = ops.toMutableList().also { it[2] = Op.Sys(SysEvent(kind, words)) }
        return EpisodePack(header, changed, interactions, pins = pins, direction = direction + table)
    }
}
