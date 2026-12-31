package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.CaseFixture.Companion.BILL
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.LONG
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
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

/** The table of somebody who taps twice, takes papers back, and lays the message that only sounds like the right one. */
@Suppress("MagicNumber") // Minutes of the story.
class HisTableTest {
    private val nell = LINE.thread

    private fun TitleSession.keep(vararg papers: Target) =
        Cases.keep(this, state.value.playback, FIRST, Cases.Table(null, persistentListOf(*papers)))

    private fun TitleSession.papers(): List<Target> = assertNotNull(Cases.refused(this, state.value)).papers

    private fun TitleSession.say(papers: List<Target>): Boolean = Cases.lay(this, state.value, null, papers) {}

    /** The same message comes twice, from the chat and from what he saved. It lies there once, and he can say his sentence. */
    @Test
    fun aMessageThatIsLaidTwiceLiesThereOnce() {
        CaseFixture(listOf(option("He came back", Grounds(listOf(leg(LINE)))))).open().use { time ->
            val session = time.director
            session.keep(LINE, LINE.copy(row = FIRST.inc()))
            time.advanceUntilIdle()
            val table = session.papers()
            assertEquals(1, table.size, "$table")
            assertTrue(session.say(table), "he can say it")
            time.advanceUntilIdle()
            assertNull(session.state.value.interaction)
        }
    }

    /** Nell did not see what the photo has to do with it, and he took it away. Then his phone went dark. */
    @Test
    fun whatHeTookAwayAfterARefusalStaysAwayAfterARestart() {
        val case = CaseFixture(listOf(option("He came back", Grounds(listOf(leg(KEY), leg(RECEIPT))))))
        case.saved().use { rig ->
            val first = case.reopen(rig)
            for (papers in listOf(listOf(KEY, PHOTO), listOf(KEY, BILL))) {
                first.keep(*papers.toTypedArray())
                rig.time.advance(LONG)
                assertTrue(first.say(papers))
                rig.time.advance(LONG)
            }
            first.keep(KEY)
            rig.time.advance(LONG)
            rig.close(first)
            assertEquals(listOf<Target>(KEY), case.reopen(rig).papers())
        }
    }

    /** Nell says yes twice, and the first one is the exhibit. Whoever lays the second one has not laid the exhibit. */
    @Test
    fun theSecondYesIsNotTheFirst() {
        val case = CaseFixture(listOf(option("He came back", Grounds(listOf(leg(KEY))))), change = ::saysYesTwice)
        for ((row, holds) in listOf(1 to true, 2 to false)) {
            case.open().use { time ->
                val session = time.director
                assertTrue(session.say(listOf(Target.Message(nell, YES, row))), "row $row can be laid")
                time.advanceUntilIdle()
                assertEquals(holds, session.state.value.interaction == null, "row $row")
            }
        }
    }

    /** This case asks for the message itself. That it is an exhibit as well takes nothing away from it. */
    @Test
    fun theMessageHoldsWhereTheCaseNamesItAndNotItsExhibit() {
        val wanted = option("He came back", Grounds(listOf(leg(Target.Message(nell, YES)))))
        CaseFixture(listOf(wanted), change = ::saysYesTwice).open().use { time ->
            val session = time.director
            assertTrue(session.say(listOf(Target.Message(nell, YES, 1))))
            time.advanceUntilIdle()
            assertNull(session.state.value.interaction)
        }
    }

    /** The case stays open while the story goes on. Nell changes the message that lies on his table, and he never kept it. */
    @Test
    fun whatNellChangesWhileItLiesThereCanStillBeSaid() {
        val sold = option("He came back", Grounds(listOf(leg(KEY))))
        CaseFixture(listOf(sold), resolve = Resolution.OPTIONAL, change = { changesItLater(it) }).open().use { time ->
            val session = time.director
            session.keep(KEY, LINE)
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            assertNotNull(Cases.board(session.state.value), "the case is still open")
            val table = session.papers()
            assertEquals(listOf(KEY, NOON), table.map { (it as? Target.Message)?.fragment ?: it })
            assertTrue(session.say(table), "what lies there can be said")
        }
    }

    /**
     * Nell takes back the message that lies on his table. The table shows the paper that is left, he says it, and she does not
     * understand him. Had she written other words it would have cost him nothing, and it costs him nothing now.
     */
    @Test
    fun whatNellTakesBackFromHisTableCostsHimNoTry() {
        for (kind in listOf(Edit.EDITED, Edit.DELETED)) {
            val sold = option("He came back", Grounds(listOf(leg(KEY))))
            CaseFixture(listOf(sold), resolve = Resolution.OPTIONAL, change = { changesItLater(it, kind) }).open().use {
                val session = it.director
                session.keep(PHOTO, LINE)
                it.advanceUntilIdle()
                session.intent(Intent.Play(Input.Send))
                it.advanceUntilIdle()
                val table = session.papers().filter { paper -> paper !is Target.Message || kind == Edit.EDITED }
                assertTrue(session.say(table), kind)
                it.advanceUntilIdle()
                val tries =
                    session.state.value.view.raw.pending
                        .attempt(FIRST)
                assertEquals(0, tries.misses, kind)
            }
        }
    }

    /** Two messages lie there, and Nell changes the second one. He reads that on his table, and it is no fault of his. */
    @Test
    fun theSecondMessageOnTheTableIsReadToo() {
        val sold = option("He came back", Grounds(listOf(leg(KEY))))
        CaseFixture(listOf(sold), resolve = Resolution.OPTIONAL, change = { changesItLater(it) }).open().use { time ->
            val session = time.director
            session.keep(CaseFixture.OTHER_LINE, LINE)
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val table = session.papers()
            assertEquals(NOON, (table.last() as Target.Message).fragment)
            assertTrue(session.say(table))
            time.advanceUntilIdle()
            val tries =
                session.state.value.view.raw.pending
                    .attempt(FIRST)
            assertEquals(0, tries.misses)
        }
    }

    private fun saysYesTwice(pack: EpisodePack): EpisodePack {
        val yes = listOf(0, 5).map { Op.Say(NELL, Body.Text(YES), pack.minute(it)) }
        val ops = listOf(pack.ops.first()) + yes + pack.ops.drop(1 + yes.size)
        val source = JsonObject(mapOf("source" to JsonPrimitive("message(${nell.value}, 10:00, \"$YES\")")))
        val direction = pack.direction + ("pin.${ops.indexOf(Op.Grant(KEY.id))}" to source)
        return EpisodePack(pack.header, ops, pack.interactions, pins = pack.pins, direction = direction)
    }

    private fun EpisodePack.minute(more: Int) = StoryInstant(header.date, StoryClock(TEN + more))

    /** Behind his first line the kiosk sold it at noon, and he has one more line to send. */
    private fun changesItLater(
        pack: EpisodePack,
        kind: String = Edit.EDITED,
    ): EpisodePack {
        val his = pack.ops.indexOf(Op.Ask(FIRST)).inc()
        val change = Op.Sys(SysEvent(kind, if (kind == Edit.EDITED) mapOf(Edit.WORDS to NOON) else emptyMap()))
        val ops =
            pack.ops.take(his.inc()) + change + Op.Say(ContactId("ash"), Body.Text("And now?")) +
                pack.ops.drop(his.inc())
        val (at, of) = listOf(his.inc(), SOLD).map { StoryLine(pack.header.season, pack.header.episode, it) }
        val table = EditTable.TABLE.run { mapOf(name to encode(EditTable(listOf(Edit(at, of))))) }
        return EpisodePack(pack.header, ops, pack.interactions, pins = pack.pins, direction = pack.direction + table)
    }

    private companion object {
        const val SOLD = 1
        const val TEN = 600
        const val YES = "Yes."
        const val NOON = "The kiosk sold it at noon"
        val NELL = ContactId("nell")
    }
}
