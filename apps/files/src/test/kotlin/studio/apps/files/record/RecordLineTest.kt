package studio.apps.files.record

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogTable
import studio.kernel.StoryClock
import studio.script.model.story.RecordKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Minutes and levels written where they are read.
internal class RecordLineTest {
    private fun line(vararg rows: String): RecordLine =
        RecordLine.of(
            rows.map { row ->
                val cells = row.split(" | ")
                val (hour, minute) = cells.first().split(":").map(String::toInt)
                LogEntry(StoryClock(hour * 60 + minute), cells[1], cells.drop(2).toPersistentList())
            },
        )

    private fun RecordLine.legs() = legs.map { Triple(it.from.minute, it.to.minute, it.charging) }

    private fun RecordLine.blocks() = blocks.map { Triple(it.name, it.from, it.to) }

    @Test
    fun theBatteryDrainsAndCharges() {
        val battery = line("08:00 | 90 %", "08:30 | 84%", "09:00 | Plugged in | 80 %", "09:30 | 95 %", "10:00 | 95 %")
        assertEquals(listOf(90, 84, 80, 95, 95), battery.points.map { it.value })
        assertEquals(
            listOf(
                Triple(480, 510, false),
                Triple(510, 540, false),
                Triple(540, 570, true),
                Triple(570, 600, false),
            ),
            battery.legs(),
        )
        assertEquals(0..1_440, battery.hours)
    }

    @Test
    fun aSilenceInTheRegisterIsAGapInTheLine() {
        val silent = line("21:00 | 64 %", "21:30 | 62 %", "22:00 | 61 %", "23:05 | 58 %", "23:35 | 56 %")
        assertEquals(
            listOf(1_260 to 1_290, 1_290 to 1_320, 1_385 to 1_415),
            silent.legs().map { it.first to it.second },
        )

        val off = line("21:00 | 64 %", "21:30 | Switched off", "22:00 | 61 %", "22:30 | 60 %")
        assertEquals(
            listOf(1_320 to 1_350),
            off.legs().map { it.first to it.second },
            "Nobody knows the level at 21:30",
        )
        assertEquals(4, off.points.size, "The row is still there to be tapped")
        assertNull(off.points[1].value)
    }

    @Test
    fun aDayThatEndsAtMidnightHasTwentyFourHours() {
        val day = line("23:00 | 20 %", "23:30 | 18 %", "00:00 | 17 %")
        assertEquals(listOf(1_380, 1_410, 1_440), day.points.map { it.minute })
        assertEquals(0..1_440, day.hours)
        val night = line("22:10 | 20 %", "23:30 | 18 %", "00:20 | 17 %")
        assertEquals(1_460, night.points.last().minute)
        assertEquals(1_320..1_500, night.hours)
        val block = line("23:10 | Desk | 00:00", "23:59 | Attic | 01:30")
        assertEquals(listOf(Triple("Desk", 1_390, 1_440), Triple("Attic", 1_439, 1_530)), block.blocks())
    }

    @Test
    fun theNewestRowOnTopKeepsItsNumber() {
        val newest = line("12:00 | 40 %", "11:00 | 50 %", "10:00 | 60 %")
        assertEquals(listOf(3 to 600, 2 to 660, 1 to 720), newest.points.map { it.row to it.minute })
        assertEquals(2, newest.legs.size)
        assertEquals(1, newest.nearest(715)?.row)
    }

    @Test
    fun aBlockLastsAsLongAsTheRowsSay() {
        val said = line("09:10 | Desk | 10:40", "10:40 | Desk | 11:00", "11:00 | Garden", "15:00 | Desk")
        assertEquals(
            listOf(
                Triple("Desk", 550, 660),
                Triple("Garden", 660, 660),
                Triple("Desk", 900, 900),
            ),
            said.blocks(),
            "A row without an end is a mark, whatever comes next",
        )
        assertEquals(1, said.nearest(600)?.row)
        val sampled = line("09:00 | Desk", "09:15 | Desk", "09:30 | Desk", "11:00 | Desk", "11:15 | Attic")
        assertEquals(
            listOf(Triple("Desk", 540, 570), Triple("Desk", 660, 660), Triple("Attic", 675, 675)),
            sampled.blocks(),
        )
    }

    @Test
    fun stepsAreCountedAndTextsAreNot() {
        val steps = line("08:00 | 1,240 steps", "09:00 | १२० कदम", "10:00 | Room 12", "11:00 | 12.5", "12:00 | 0")
        assertEquals(listOf(1_240, 120, null, null, 0), steps.points.map { it.value })
        assertEquals(1_240, steps.highest)
        assertEquals(60, steps.step)
    }

    @Test
    fun anEmptyRegisterAndASingleRowDrawNothingThatIsNotThere() {
        val empty = line()
        assertTrue(empty.points.isEmpty() && empty.legs.isEmpty() && empty.blocks.isEmpty())
        assertNull(empty.nearest(0))
        assertEquals(0..1_440, empty.hours)
        assertTrue(line("08:00 | 90 %").legs.isEmpty())
    }

    @Test
    fun aKindNobodyKnowsIsThePlainRegister() {
        fun kind(word: String?): RecordKind? {
            val row = JsonObject(mapOf("time" to JsonPrimitive("08:00"), "text" to JsonPrimitive("Open")))
            val fields =
                mapOf("rows" to JsonArray(listOf(row))) + listOfNotNull(word).associate { "kind" to JsonPrimitive(it) }
            return LogTable.read(JsonObject(fields)).also { assertEquals(1, it.rows.size) }.kind
        }
        assertEquals(RecordKind.entries, RecordKind.entries.map { kind(it.wire) })
        assertNull(kind("weather"))
        assertNull(kind(null))
    }
}
