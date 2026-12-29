package studio.apps.files.record

import kotlinx.collections.immutable.toPersistentList
import studio.apps.files.log.LogEntry
import studio.kernel.StoryClock
import studio.script.model.story.RecordKind.Form
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Minutes of a day and places on the drawing, written where they are read.
internal class RecordHoursTest {
    @Test
    fun `the clock under the drawing has whole steps and never more than five`() {
        assertEquals(listOf(0, 360, 720, 1_080, 1_440), hours(Form.LINE, "08:00 | 90 %").marks)
        val night = hours(Form.LINE, "22:10 | 20 %", "23:30 | 18 %", "00:20 | 17 %")
        assertEquals(listOf(1_320, 1_380, 1_440, 1_500), night.marks)
        val long = hours(Form.LINE, "13:20 | 90 %", "23:00 | 40 %", "02:00 | 30 %")
        assertEquals(listOf(900, 1_080, 1_260, 1_440), long.marks, "Three hours each, on the clock and not on the edge")
    }

    @Test
    fun `a finger on a silence still means the nearest row`() {
        val battery = hours(Form.LINE, "06:00 | 90 %", "12:00 | 50 %", "18:00 | 20 %")
        assertEquals(0.25f, battery.place(360))
        assertEquals(listOf(1, 1, 2, 3), listOf(0f, 0.3f, 0.5f, 1f).map { battery.row(it, 0.5f) })
        assertEquals(listOf(0.9f, 0.5f, 0.2f), battery.line.points.map(battery::height))
        assertNull(hours(Form.LINE).row(0.5f, 0.5f))
    }

    @Test
    fun `few names have a lane each and a finger in a lane means that name`() {
        val rows = arrayOf("08:00 | Desk | 10:00", "09:00 | Garden | 12:00", "14:00 | Desk | 15:00")
        val places = hours(Form.BLOCKS, *rows)
        assertEquals(listOf("Desk", "Garden"), places.lanes)
        val half = 570f / 1_440
        assertEquals(listOf(1, 2, 2), listOf(0f, 0.6f, 1f).map { places.row(half, it) })
        val many = hours(Form.BLOCKS, *Array(6) { "0$it:00 | Note $it" })
        assertEquals(emptyList(), many.lanes, "The rows say the names")
        assertEquals(4, many.row(3f / 24, 0.9f))
        assertEquals(emptyList(), hours(Form.BARS, *rows).lanes)
    }

    @Test
    fun `steps are measured by their highest bar and none at all is no bar`() {
        val steps = hours(Form.BARS, "08:00 | 400 steps", "09:00 | 100 steps", "10:00 | Switched off", "11:00 | 0")
        assertEquals(listOf(1f, 0.25f, null, 0f), steps.line.points.map(steps::height))
        assertEquals(60f / 1_440, steps.bar)
        assertEquals(listOf<Float?>(0f), hours(Form.BARS, "08:00 | 0").run { line.points.map(::height) })
    }

    private fun hours(
        form: Form,
        vararg rows: String,
    ) = RecordHours(RecordLine.of(rows.map(::entry)), form)
}

/** "08:00 | Desk | 10:00": when, what, and the other cells. */
@Suppress("MagicNumber") // The place of a cell.
internal fun entry(row: String): LogEntry {
    val cells = row.split(" | ")
    val clock = StoryClock.parse(cells.first()).getOrNull() ?: error("No clock in '$row'")
    return LogEntry(clock, cells[1], cells.drop(2).toPersistentList())
}
