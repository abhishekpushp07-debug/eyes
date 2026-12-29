package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.log.*
import studio.apps.files.scan.*
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.*

class TimeParseTest {
    private val day = StoryDate(2000, 2, 29)
    private fun at(minute: Int) = StoryInstant(day, StoryClock(minute))
    private fun parse(raw: String, word: String = "to") = TimeParse.parse(raw, day, word)

    @Test fun dottedColonRangeAndUntimedCells() {
        assertEquals(RowTime(at(17 * 60)), parse("17.00"))
        assertEquals(parse("17.00"), parse("17:00"))
        assertEquals(RowTime(at(120), at(140)), parse("02.00 to 02.20"))
        assertNull(parse("Round: 3rd"))
    }

    @Test fun literalRangeWordAndWhitespaceAreIndependentOfClockPunctuation() {
        assertEquals(RowTime(at(0), at(1439)), parse(" 0:00 \t[+]  23.59 ", "[+]"))
        assertEquals(RowTime(at(60), at(120)), parse("01:00 : 02:00", ":"))
        assertEquals(RowTime(at(10)), parse("00:10 to 00.10"))
        assertNull(parse("01:00 to 02:00", "until"))
        assertNull(parse("01:00 to 02:00", ""))
    }

    @Test fun badOrIncompleteEndpointsDoNotTurnIntoOneDot() {
        for (raw in listOf("", "24.00", "11:60", "1.2", "x 10:00", "2:00 to", "2:00to2:01", "2:01 to 2:00",
            "1:00 to 2:00 to 3:00", "0:00 to 24:30", "12:00 to x")) {
            assertNull(raw, parse(raw))
        }
    }

    private val paper = Document("f", "r", listOf(
        Page(listOf(
            Heading(listOf("h")), Row(listOf("u", "v")), Rule(),
            Row(listOf("2:00", "a"), Hand.HAND_A), Row(listOf("", "b"), Hand.HAND_B)
        )),
        Page(listOf(Row(listOf("u", "v")), Row(listOf("3.00", "c"), Hand.HAND_B))),
    ), DocMeta())
    private val pages = listOf(ScanLines(paper, 1, emptyList()), ScanLines(paper, 2, listOf(
        Region(0.0, 0.0, 1.0, .4), Region(0.0, .4, 1.0, 1.0)
    )))
    private fun target(line: Int) = LineTarget("f", line)
    private val log = LogViewerV2(pages, setOf(target(2), target(5)), mapOf(
        target(3) to RowTime(at(120)), target(6) to RowTime(at(180))
    ))

    @Test fun duplicateMissingOutOfOrderAndForeignPagesCannotAliasRows() {
        val foreign = ScanLines(paper.copy(id = "g"), 2, emptyList())
        for (invalid in listOf(pages.reversed(), pages.take(1), List(2) { pages[0] }, listOf(pages[0], foreign))) {
            assertThrows(IllegalArgumentException::class.java) { LogViewerV2(invalid, emptySet(), emptyMap()) }
        }
    }

    @Test fun headersAndUntimedRowsKeepTheirDocumentAddressesOutsideTheAxis() {
        assertEquals(listOf(3, 4, 6), log.rows.map { it.source.target.line })
        assertEquals(listOf(1, 3), log.axis.map { it.number })
        assertEquals(listOf("u", "v"), log.rows.last().headings)
        assertEquals(listOf(Hand.HAND_A, Hand.HAND_B, Hand.HAND_B), log.rows.map { it.hand })
        assertNull(log.rows.first().source.region)
        assertFalse(log.select(target(2)))
        assertNull(log.first)
    }

    @Test fun nonAdjacentReverseSelectionFromPhotoAndTypedRowProducesBothEnds() {
        val hit = requireNotNull(pages.last().hit(.2, .8))
        assertTrue(log.select(hit.target))
        assertNull(log.interval())
        assertTrue(log.select(target(3)))
        assertSame(hit, log.second?.source)
        assertEquals("2:00/3.00", log.bar { a, b -> a.cells.first() + "/" + b.cells.first() })
        assertEquals(RowTime(at(120), at(180)), log.interval())
        assertTrue(log.select(target(4)))
        assertNull(log.second)
        assertTrue(log.select(target(3)))
        assertEquals("1-2", log.bar { a, b -> "${a.number}-${b.number}" })
        assertNull(log.interval())
        assertFalse(log.select(LineTarget("g", 3)))
        assertNull(log.first)
        assertNull(log.second)
    }

    @Test fun optionalHeadingsAndRangeEndpointsStayIndependentOfPresentation() {
        val page = Page(listOf(Row(listOf("a")), Row(listOf("b"))))
        val lines = ScanLines(paper.copy(pages = listOf(page)), 1, emptyList())
        val viewer = LogViewerV2(listOf(lines), emptySet(), mapOf(
            target(1) to RowTime(at(175), at(220)), target(2) to RowTime(at(150))
        ))
        assertNull(viewer.rows.first().headings)
        assertTrue(viewer.select(target(1)))
        assertTrue(viewer.select(target(2)))
        assertEquals(RowTime(at(150), at(220)), viewer.interval())
    }
}
