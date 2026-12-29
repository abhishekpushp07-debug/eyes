package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.test.runTest
import studio.engine.EngineFixture
import studio.engine.director.RevealedWorld
import studio.engine.paper.Desk.kept
import studio.engine.paper.Desk.page
import studio.engine.paper.Desk.play
import studio.engine.session.SessionState
import studio.engine.sitting.Room
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.line
import studio.engine.sitting.nell
import studio.engine.sitting.says
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Quote
import studio.script.model.story.QuoteTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Somebody reads his own sentence out to him, episodes later. */
internal class QuotesTest {
    private val form =
        Desk.form.copy(clauses = Desk.form.clauses.map { if (it.id == "knew") it.copy(says = listOf("knew")) else it })
    private val first = Desk.episode(form)

    /** What a finished episode gives back: the codes of its result, played again. */
    private fun EngineFixture.signed(vararg picked: String): List<WrittenPaper> {
        val again = play(*kept(play(page(*picked))).inputs.toTypedArray()).first
        return RevealedWorld(again, again.seq, second).signedStatements()
    }

    private class Shelf(
        private val old: List<WrittenPaper>,
    ) : WrittenPapers {
        var asked = NONE

        override fun now(frame: SessionState): PersistentList<WrittenPaper> =
            error("The row knows better what came before it")

        override suspend fun earlier(frame: SessionState): PersistentList<WrittenPaper> {
            asked++
            return old.toPersistentList()
        }
    }

    /** Tonight he signs the same form once more, between two lines that quote it. */
    private fun evening(says: String = "knew"): Room {
        val ops =
            listOf(
                enter(desk),
                says(nell, "Before."),
                says(nell, "Page one."),
                Op.Ask(NONE),
                says(nell, "Page two."),
                Op.Lock("End", true),
            )
        val signature = OptionDef("Signed", targets = listOf(ClauseTarget(listOf("tuesday"), ClauseTerms())))
        val quotes = listOf(PAGE_ONE, PAGE_TWO).associate { "q$it" to Quote(line(it), AssetId("form"), says) }
        return Room(
            ops,
            listOf(InteractionDef(Presentation.TOOL, "statement", Resolution.COMMIT, "Sign.", null, listOf(signature))),
            mapOf(QuoteTable.TABLE.name to QuoteTable.TABLE.encode(quotes)),
            statements = mapOf("first" to form),
        )
    }

    private fun Room.row(pc: Int) = assertNotNull((NONE..world.seq).firstOrNull { frame().view.pcOf(it) == pc })

    private fun Quotes.Quoted?.read() = this?.run { words to struck }

    /** Every page of the form that is taken: each sentence missing, standing or struck out. */
    @Test
    fun whatHeWroteIsReadOutLetterByLetterOrNotAtAll() =
        runTest {
            val states = listOf<(String) -> String?>({ null }, { it }, { "~$it" })
            val pages =
                form.clauses.map { it.id }.fold(listOf(emptyList<String>())) { pages, id ->
                    pages.flatMap { page -> states.map { page + listOfNotNull(it(id)) } }
                }
            val taken = pages.filter { "opened" in it && ("tuesday" !in it || "monday" !in it) }
            assertEquals(TAKEN, taken.size)
            for (says in listOf("knew", "day")) {
                val room = evening(says)
                for (page in taken) {
                    val quotes = Quotes(Shelf(first.signed(*page.toTypedArray()))).apply { prepare(room.frame()) }
                    val his = form.clauses.filter { says in it.says }
                    val standing = his.firstOrNull { it.id in page }?.let { it.text to false }
                    val struck = his.firstOrNull { "~${it.id}" in page }?.let { it.text to true }
                    assertEquals(
                        standing ?: struck,
                        quotes.at(room.frame(), room.row(PAGE_ONE)).read(),
                        "$says of $page",
                    )
                }
            }
        }

    @Test
    fun onlyTheLineThatQuotesHimCarriesItAndOnlyOnceItIsSeen() =
        runTest {
            val room = evening()
            val quotes = Quotes(Shelf(first.signed("opened", "knew"))).apply { prepare(room.frame()) }
            val row = room.row(PAGE_ONE)
            assertNull(quotes.at(room.frame(row.dec()), row))
            val quoted = assertNotNull(quotes.at(room.frame(row), row))
            assertEquals(
                "Statement" to "I knew it was empty.",
                quoted.paper.title to quoted.paper.lines[quoted.line].text,
            )
            assertNull(quotes.at(room.frame(), row.dec()))
        }

    /** The line in the evening stays what it was when he heard it, whatever he signs afterwards. */
    @Test
    fun aPaperIsQuotedFromTheMinuteItWasSigned() =
        runTest {
            val room = evening()
            val quotes = Quotes(Shelf(first.signed("opened", "knew"))).apply { prepare(room.frame()) }
            val before = quotes.at(room.frame(), room.row(PAGE_ONE)).read()
            room.play(Input.Submit(NONE, ClauseTarget(listOf("~knew", "monday"))))
            assertEquals(
                "I knew it was empty." to true,
                quotes.at(room.frame(), room.row(PAGE_TWO)).read(),
                "tonight's page",
            )
            assertEquals("I knew it was empty." to false, before)
            assertEquals(before, quotes.at(room.frame(), room.row(PAGE_ONE)).read())
        }

    @Test
    fun theOldPapersAreAskedForOnceAnEvening() =
        runTest {
            val room = evening()
            val shelf = Shelf(first.signed("opened", "knew"))
            val quotes = Quotes(shelf)
            assertNull(
                quotes.at(room.frame(), room.row(PAGE_ONE)),
                "not on the table yet, and the line stands without it",
            )
            repeat(TWICE) { quotes.prepare(room.frame()) }
            repeat(TWICE) { assertNotNull(quotes.at(room.frame(), room.row(PAGE_ONE))) }
            assertEquals(TWICE.dec(), shelf.asked)
            val other =
                room.frame().run {
                    copy(
                        view =
                            RevealedWorld(
                                view.raw.copy(episode = episode.copy(episode = LATER)),
                                view.revealed,
                                view.pack,
                            ),
                    )
                }
            quotes.prepare(other)
            assertEquals(TWICE, shelf.asked, "another evening")
        }

    private companion object {
        const val NONE = 0
        const val TWICE = 2
        const val LATER = 9
        const val PAGE_ONE = 2
        const val PAGE_TWO = 4
        const val TAKEN = 24
    }
}
