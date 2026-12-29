package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.ReaderView
import studio.apps.files.scan.*
import studio.script.model.ir.*
import studio.surfaces.clock.ClockModel
import studio.surfaces.lists.ListLinker
import studio.surfaces.tool.PictureRows
import studio.surfaces.tool.PictureRows.Entry
import studio.surfaces.tool.PictureRows.Span

internal class PictureRowsTest {
    private data class Key(val file: String, val row: Int)

    private val doc = Document("s", "table", listOf(Page(listOf(
        Heading(listOf("H")), Row(listOf("A")), Row(listOf("B")), Row(listOf("C…")), Row(listOf("…")),
    ))), DocMeta())
    private val lines = ScanLines(doc, 1, List(5) { Region(0.0, it / 5.0, 1.0, (it + 1) / 5.0) })
    private val entries = listOf(7, 9, 11, 18).mapIndexed { index, row ->
        val source = lines.lines[index + 1]
        Entry(source.target, Key("s", row), source.words, listOf(21L, 22L, 23L).getOrNull(index)?.let { Span(it) })
    }
    private val photo = PictureRows(entries)
    private val page = ScanPage(lines, "decoded", false, object : LineActions {
        override fun available(target: LineTarget) = emptySet<LineAction>()
        override fun dispatch(target: LineTarget, action: LineAction) = false
    })

    private fun press(y: Double) = photo.longPress(0.5, y) { x, at ->
        if (page.longPress(x, at)) page.selected else null
    }

    @Test fun thirdRowMatchesReaderAndHasAClockDot() {
        val submitted = mutableListOf(requireNotNull(press(0.7)))
        val reader = ReaderView(1f, true).Page(page)
        page.clear()
        assertTrue(reader.select(reader.lines[3]))
        submitted += requireNotNull(photo.select(page.selected))
        assertEquals(listOf(Key("s", 11), Key("s", 11)), submitted)
        assertEquals(listOf(Span(21), Span(22), Span(23)), photo.axis.map { it.minutes })
        assertSame(photo.axis.last().target, submitted.last())
    }

    @Test fun oneScanFeedsActualClockAndListWithoutInventingTimeOrRestoringText() {
        val marks = ClockModel(listOf(ClockModel.photograph("stamp", photo))).lanes.single().statements
        assertEquals(listOf(21L, 22L, 23L), marks.map { it.minutes.from })
        assertTrue(marks.all { it.dot })
        assertEquals(entries.take(3).map { it.target }, marks.map { it.row })
        val rows = ListLinker.photograph("scan", photo).rows
        assertEquals(listOf("A", "B", "C…", "…"), rows.map { it.words })
        assertEquals(entries.map { it.target }, rows.map { it.target })
        assertSame(press(0.7), rows[2].target)
        assertSame(rows[2].target, marks.last().row)
    }

    @Test fun preserveOnlyReadableWordsAndUntimedTargets() {
        assertEquals(listOf("A", "B", "C…", "…"), photo.column.map { it.words })
        assertEquals(Key("s", 18), press(1.0))
        assertNull(photo.column.last().minutes)
    }

    @Test fun headerMissAndForeignLineCannotRepeatThePreviousRow() {
        assertNotNull(press(0.7))
        assertNull(press(0.0))
        assertNull(press(Double.NaN))
        assertNull(press(1.1))
        assertNull(photo.longPress(0.5, 0.7) { _, _ -> null })
        assertNull(photo.select(LineTarget("other", 4)))
        assertNull(photo.select(null))
    }

    @Test fun rejectAmbiguousMappingsAndReversedTimes() {
        val first = entries.first()
        assertThrows(IllegalArgumentException::class.java) { PictureRows(entries + first.copy(target = Key("s", 19))) }
        assertThrows(IllegalArgumentException::class.java) { PictureRows(entries + first.copy(line = LineTarget("s", 6))) }
        assertThrows(IllegalArgumentException::class.java) { Span(9, 3) }
    }
}
