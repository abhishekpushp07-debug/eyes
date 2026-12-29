package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.bind.LedgerBook.End
import studio.script.compiler.bind.LedgerBook.Paper
import studio.script.compiler.bind.LedgerBook.Subject
import studio.script.compiler.bind.LedgerBook.Who
import studio.script.compiler.lower.PaperLine
import studio.script.compiler.lower.PaperRows
import studio.script.model.ir.FileContent
import studio.script.model.story.gaps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Hours and line numbers of made-up papers.
internal class PaperRowsTest {
    private val cast = SmallTitle("* Quiet").source.cast
    private val day = StoryDate(2028, 11, 9)
    private val label =
        Paper(AssetId("label"), Subject(false, "glove"), Who.In(0), End.In(1), emptySet(), null, SourceRef("b", 3))
    private val book =
        label.copy(subject = Subject(true, "gate"), who = Who.Always(ContactId("runa")), end = End.After(60))

    private fun Paper.read(rows: String): Outcome<List<PaperLine>> {
        val record = Json.parseToJsonElement("""{"columns":["Until"],"rows":[$rows]}""").jsonObject
        return PaperRows(this, cast).read(day, assertNotNull(FileContent.Log.Table.read(record)))
    }

    private fun row(
        time: String,
        text: String,
        until: String,
    ) = """{"time":"$time","text":"$text","cells":["$until"]}"""

    private fun List<PaperLine>.gaps(name: String) =
        mapNotNull { it.held }
            .gaps(
                name,
            ).map { "${it.from.date} ${it.from.clock} - ${it.until.date} ${it.until.clock}" }

    @Test
    fun handsThatDoNotMeetLeaveTheirGapAlsoPastMidnight() {
        val rows = listOf(row("18:05", "Tove", "23:50"), row("00:20", "RASK", "06:10"), row("09:40", "Runa", "-"))
        val lines = assertNotNull(label.read(rows.joinToString()).getOrNull())
        assertEquals(listOf("tove", "rask", "runa"), lines.map { it.held?.by?.value })
        assertEquals(null, lines.last().held?.until)
        assertEquals(
            listOf("9 Nov 2028 23:50 - 10 Nov 2028 00:20", "10 Nov 2028 06:10 - 10 Nov 2028 09:40"),
            lines.gaps("glove"),
        )
    }

    @Test
    fun aRoundCoversItsHourAndTheOneNobodyWalkedIsMissing() {
        val rows = listOf("22:00", "23:00", "01:00", "02:00").joinToString { row(it, "Round", "all quiet") }
        val lines = assertNotNull(book.read(rows).getOrNull())
        assertEquals(listOf("10 Nov 2028 00:00 - 10 Nov 2028 01:00"), lines.gaps("gate"))
    }

    @Test
    fun aLineThatLiesStandsOnThePaperAndNotInTheLedger() {
        val rows = listOf("22:00", "23:00", "00:00").joinToString { row(it, "Round", "all quiet") }
        val lines = assertNotNull(book.copy(forged = setOf(2)).read(rows).getOrNull())
        assertEquals(listOf(1, 2, 3), lines.map { it.number })
        assertEquals(listOf("9 Nov 2028 23:00 - 10 Nov 2028 00:00"), lines.gaps("gate"))
    }

    @Test
    fun everythingThatCannotBeReadIsNamed() {
        val bad =
            mapOf(
                label.copy(forged = setOf(2)) to row("18:05", "Tove", "19:00"),
                label to row("18:05", "Nobody Known", "19:00"),
                label.copy(end = End.In(2)) to row("18:05", "Tove", "19:00"),
                label.copy(ref = SourceRef("b", 9)) to row("18:05", "Tove", "19 h"),
            )
        for ((paper, rows) in bad) {
            val problem = paper.read(rows).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_FACT_INVALID to paper.ref, problem.code to problem.ref)
        }
    }
}
