package studio.script.compiler.check

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.compiler.SmallTitle
import studio.script.model.ir.FileContent
import studio.script.model.story.Paper
import studio.script.model.story.gaps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Hours and line numbers of made-up papers.
internal class PaperLinesTest {
    private val cast = SmallTitle("* Quiet").source.cast
    private val day = StoryDate(2028, 11, 9)
    private val label = Paper(AssetId("label"), thing = "glove", who = 0, until = 1)
    private val book = Paper(AssetId("book"), place = "gate", by = ContactId("runa"), covers = 60)

    private fun Paper.read(
        rows: String,
        fault: (String) -> Unit = { error(it) },
    ): List<PaperLine> {
        val record = Json.parseToJsonElement("""{"columns":["Until"],"rows":[$rows]}""").jsonObject
        return PaperLines(this, cast, fault).read(day, assertNotNull(FileContent.Log.Table.read(record)))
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
        val lines = label.read(rows.joinToString())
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
        val lines = book.read(rows)
        assertEquals(listOf("10 Nov 2028 00:00 - 10 Nov 2028 01:00"), lines.gaps("gate"))
    }

    @Test
    fun aLineThatLiesStandsOnThePaperAndNotInTheLedger() {
        val rows = listOf("22:00", "23:00", "00:00").joinToString { row(it, "Round", "all quiet") }
        val lines = book.copy(forged = listOf(2)).read(rows)
        assertEquals(listOf(1, 2, 3), lines.map { it.number })
        assertEquals(listOf("9 Nov 2028 23:00 - 10 Nov 2028 00:00"), lines.gaps("gate"))
    }

    @Test
    fun everythingThatCannotBeReadIsNamed() {
        val bad =
            mapOf(
                label.copy(forged = listOf(2)) to row("18:05", "Tove", "19:00"),
                label to row("18:05", "Nobody Known", "19:00"),
                label.copy(until = 2) to row("18:05", "Tove", "19:00"),
                label.copy(who = 3, until = null, covers = 9) to row("18:05", "Tove", "19:00"),
                label.copy(place = "x") to row("18:05", "Tove", "19 h"),
            )
        for ((paper, rows) in bad) {
            val faults = mutableListOf<String>()
            paper.read(rows, faults::add)
            assertEquals(1, faults.size, "$paper $faults")
        }
    }
}
