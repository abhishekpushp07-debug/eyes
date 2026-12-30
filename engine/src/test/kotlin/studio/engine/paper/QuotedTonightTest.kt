package studio.engine.paper

import kotlinx.collections.immutable.persistentListOf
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

/** He signs the same form twice in one evening, and after each signature somebody reads it out to him. */
internal class QuotedTonightTest {
    private val form =
        Desk.form.copy(clauses = Desk.form.clauses.map { if (it.id == "knew") it.copy(says = listOf("knew")) else it })

    /** With [shown] false the title does not show what he chose, and the next line comes at the very signature. */
    private fun evening(
        shown: Boolean,
        other: AssetId = AssetId("form"),
    ): Room {
        val ops =
            listOf(
                enter(desk),
                says(nell, "Sign here."),
                Op.Ask(FIRST),
                says(nell, "So you say."),
                Op.Ask(SECOND),
                says(nell, "And now you say."),
                Op.Lock("End", true),
            )
        val any = OptionDef("Signed", targets = listOf(ClauseTarget(listOf("tuesday"), ClauseTerms())))
        val sheet = InteractionDef(Presentation.TOOL, "statement", Resolution.COMMIT, "Sign.", null, listOf(any))
        val quotes = quoting.associate { "q$it" to Quote(line(it), AssetId("form"), "knew") }
        return Room(
            ops,
            listOf(sheet, sheet),
            mapOf(QuoteTable.TABLE.name to QuoteTable.TABLE.encode(quotes)),
            statements =
                mapOf("first" to FIRST, "second" to SECOND).mapValues { (_, ask) ->
                    val paper = if (ask == FIRST) AssetId("form") else other
                    form.copy(at = line(ops.indexOf(Op.Ask(ask))), paper = form.paper?.copy(id = paper))
                },
            showActions = shown,
        )
    }

    private fun Room.sign(
        ask: Int,
        vararg page: String,
    ) = play(Input.Submit(ask, ClauseTarget(page.toList())))

    @Test
    fun everyLineReadsOutTheSheetHeSignedLastBeforeIt() {
        for (shown in listOf(true, false)) {
            val room = evening(shown)
            room.sign(FIRST, "monday", "knew")
            room.sign(SECOND, "monday", "~knew")
            val frame = room.frame()
            val rows = quoting.map { pc -> (FIRST..room.world.seq).first { frame.view.pcOf(it) == pc } }
            val signed =
                frame.view
                    .signatures()
                    .map { (row) -> row }
                    .reversed()
            assertEquals(!shown, signed == rows, "does the line stand at the signature?")
            val papers = WrittenPapers({ persistentListOf() }, { persistentListOf() })
            val read = rows.map { assertNotNull(papers.quoted(frame, it)).run { words to struck } }
            assertEquals(listOf(false, true).map { "I knew it was empty." to it }, read)
        }
    }

    /** He signs another paper later. What is read out is still the one the line speaks of. */
    @Test
    fun aLineIsReadFromItsOwnPaper() {
        val room = evening(shown = true, other = AssetId("another"))
        room.sign(FIRST, "monday", "knew")
        room.sign(SECOND, "monday", "~knew")
        val frame = room.frame()
        val row = (FIRST..room.world.seq).first { frame.view.pcOf(it) == quoting.last() }
        val read = WrittenPapers({ persistentListOf() }, { persistentListOf() }).quoted(frame, row)
        assertEquals(AssetId("form") to false, assertNotNull(read).run { paper.id to struck })
    }

    @Suppress("MagicNumber") // Two lines of the script.
    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        val quoting = listOf(3, 5)
    }
}
