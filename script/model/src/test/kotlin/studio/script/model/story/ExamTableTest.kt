package studio.script.model.story

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.PhoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
class ExamTableTest {
    private val found = PhoneId("found")
    private val exam = Exam(found, 40, LookCost(chat = 4), "Bag 7", ContactId("clerk"))

    private fun json(table: ExamTable) = ExamTable.TABLE.encode(table)

    @Test
    fun `an examination survives the wire and belongs to one phone`() {
        val table = ExamTable(listOf(exam, Exam(PhoneId("spare"))))
        assertEquals(emptyList(), table.faults())
        assertEquals(table, ExamTable.TABLE.decode(json(table)))
        assertEquals(exam, table.of(found))
        assertNull(table.of(PhoneId("mine")))
        assertNull(table.of(PhoneId("spare"))?.minutes)
    }

    @Test
    fun `the pack writes every cost down so that a later default cannot change an old save`() {
        val wire = """{"exam":[{"phone":"spare","cost":{"chat":3,"paper":2,"picture":1}}]}"""
        val spare = Exam(PhoneId("spare"))
        assertEquals(wire, json(ExamTable(listOf(spare))).toString())
        val shy = ExamTable(listOf(spare.copy(previews = false)))
        assertEquals(wire.replace("}}]", "},\"previews\":false}]"), json(shy).toString())
        assertEquals(shy, ExamTable.TABLE.decode(json(shy)))
    }

    @Test
    fun `each fault is named and one bad row leaves no table`() {
        fun fault(row: Exam): String? {
            val table = ExamTable(listOf(exam, row))
            val found = table.faults().singleOrNull() ?: return null
            assertNull(ExamTable.TABLE.decode(json(table)))
            assertEquals("exam" to 1, found.table to found.row)
            return found.text
        }
        val row = exam.copy(phone = PhoneId("spare"))
        assertNull(fault(row))
        assertNull(fault(row.copy(cost = LookCost(picture = 0))))
        for (minutes in listOf(0, 1_441)) {
            val text = "minutes = $minutes must be 1 to 1440, or left out for no limit"
            assertEquals(text, fault(row.copy(minutes = minutes)))
        }
        assertNull(fault(row.copy(minutes = 1_440)))
        for (cost in listOf(LookCost(paper = -1), LookCost(chat = 1_441), LookCost(picture = Int.MAX_VALUE))) {
            assertEquals("chat, paper and picture must be 0 to 1440", fault(row.copy(cost = cost)))
        }
        assertNull(fault(row.copy(cost = LookCost(1_440, 0, 0))))
        assertEquals("note must be one line of text", fault(row.copy(note = "two\nlines")))
        assertEquals("phone found has an examination already, keep one row", fault(exam))
    }
}
