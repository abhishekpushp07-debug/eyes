package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.script.model.story.LockPad.Kind.DIGITS
import studio.script.model.story.LockPad.Kind.PATTERN
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class LockDefTest {
    private val phone = LockDef.Door.Phone(PhoneId("found"))
    private val lock = LockDef("glass", LockPad(DIGITS, 4, listOf(9, 0, 4, 1)), 5, phone, line(12))
    private val drawer =
        LockDef("drawer", LockPad(PATTERN, 5, emptyList()), 4, LockDef.Door.Folder("trips"), line(30))

    private fun line(pc: Int) = StoryLine(SeasonId("s1"), 1, pc)

    private fun json(table: LockTable) = LockTable.TABLE.encode(table)

    private fun read(table: JsonObject) = LockTable.TABLE.decode(table)

    private fun fault(change: LockDef.() -> LockDef) = LockTable(listOf(lock.change())).faults().singleOrNull()?.text

    @Test
    fun `locks survive the wire and are found by their question`() {
        val table =
            LockTable(listOf(lock, drawer, lock.copy(id = "box", before = LockDef.Door.Album("old"), at = line(40))))
        assertEquals(emptyList(), table.faults())
        assertEquals(table, read(json(table)))
        assertEquals(drawer, table.at(30))
        assertNull(table.at(31))
    }

    @Test
    fun `a door is one phone, one folder or one album`() {
        val good = json(LockTable(listOf(lock))).toString()
        assertContains(good, """"before":{"phone":"found"}""")
        for (door in listOf("""{}""", """{"phone":"found","album":"old"}""", """{"room":"found"}""")) {
            assertNull(read(Json.parseToJsonElement(good.replace("""{"phone":"found"}""", door)) as JsonObject), door)
        }
    }

    @Test
    fun `the marks on the glass never tell the order of the code`() {
        assertEquals(listOf(0, 1, 4, 9), lock.pad.marks)
        val told = json(LockTable(listOf(lock))).toString().replace("[0,1,4,9]", "[9,0,4,1]")
        assertNull(read(Json.parseToJsonElement(told) as JsonObject))
    }

    @Test
    fun `one bad row or one unknown key and there is no table at all`() {
        val good = json(LockTable(listOf(lock)))
        assertNotNull(read(good))
        assertNull(read(JsonObject(good + ("answer" to JsonPrimitive("1904")))))
        assertNull(read(JsonObject(emptyMap())))
        val bad = good.toString().replace(""""minutes":5""", """"minutes":0""")
        assertNull(read(Json.parseToJsonElement(bad) as JsonObject))
    }

    @Test
    fun `each fault is named with the number that was found`() {
        for (minutes in listOf(0, 1_441)) {
            val text = "minutes = $minutes must be 1 to 1440, so that a guess is neither free nor the end"
            assertEquals(text, fault { copy(minutes = minutes) })
        }
        assertEquals("at must point to a question of this episode", fault { copy(at = line(-1)) })
        for (door in listOf(LockDef.Door.Folder(""), LockDef.Door.Album("a\nb"))) {
            assertEquals("before must name its folder or album in one line of text", fault { copy(before = door) })
        }
        assertEquals("length = 3 must be 4 to 9", fault { glass(DIGITS, 3) })
        assertEquals("marks holds 5 keys for a code of 4", fault { glass(DIGITS, 4, 1, 2, 3, 4, 5) })
        assertEquals("marks holds 10, but the keys of a digits lock are 0 to 9", fault { glass(DIGITS, 4, 10) })
        val zero = "marks holds 0, but the keys of a pattern lock are 1 to 9"
        assertEquals(zero, fault { glass(PATTERN, 4, 0, 1, 2, 3) })
        val twice = "marks holds dot 2 twice, but a finger passes each dot once"
        assertEquals(twice, fault { glass(PATTERN, 4, 1, 2, 2, 3) })
        assertEquals("marks holds 3 dots, name all 4 of the pattern or none", fault { glass(PATTERN, 4, 1, 2, 3) })
        assertNull(fault { glass(DIGITS, 4, 1, 1, 2) })
    }

    /** Among the 382 sets of four and more dots, 14 have no way that keeps off the dots without a mark. */
    @Test
    fun `marks that no finger can draw are refused with the dots in between`() {
        fun fault(marks: List<Int>) = fault { copy(pad = LockPad(PATTERN, marks.size, marks)) }
        assertEquals("no finger draws marks = [2, 3, 7, 9], it would cross 5 or 6 or 8 too", fault(listOf(2, 3, 7, 9)))
        assertEquals(
            "no finger draws marks = [1, 3, 7, 9], it would cross 2 or 4 or 5 or 6 or 8 too",
            fault(listOf(1, 3, 7, 9)),
        )
        assertNull(fault(listOf(1, 2, 3, 9)), "9 2 1 3 crosses 2 again, which is marked")
        val sets = (0 until 512).map { bits -> (1..9).filter { bits shr (it - 1) and 1 == 1 } }.filter { it.size >= 4 }
        assertEquals(382 to 14, sets.size to sets.count { fault(it) != null })
    }

    @Test
    fun `the later of two rows that say the same is at fault`() {
        fun faults(second: LockDef) = LockTable(listOf(lock, second)).faults()
        val taken = RowFault("lock", 1, "id = \"glass\" is taken, give each lock its own")
        assertEquals(listOf(taken), faults(drawer.copy(id = "glass")))
        assertEquals("another lock already asks this question", faults(drawer.copy(at = line(12))).single().text)
        val there = "another lock already stands there, one thing has one lock"
        assertEquals(there, faults(drawer.copy(before = phone)).single().text)
    }

    private fun LockDef.glass(
        kind: LockPad.Kind,
        length: Int,
        vararg marks: Int,
    ) = copy(pad = LockPad(kind, length, marks.toList()))

    @Test
    fun `a pad takes what fingers can enter and says nothing about what is right`() {
        assertTrue(lock.pad.takes("1904"))
        assertTrue(lock.pad.takes("7777"))
        for (code in listOf("190", "19045", "19o4", "19 4", "१९०४", "")) assertFalse(lock.pad.takes(code), code)
    }

    @Test
    fun `a stroke takes the dot it crosses and never passes a dot twice`() {
        val pad = LockPad(PATTERN, 4, emptyList())
        for (code in listOf("1236", "2138", "5194", "1687", "12365", "123654789")) assertTrue(pad.takes(code), code)
        for (code in listOf("123", "1323", "1312", "1346", "0123", "1974", "1221")) assertFalse(pad.takes(code), code)
        assertEquals(listOf(2, 5, 5, 5, 8), listOf(1 to 3, 1 to 9, 3 to 7, 4 to 6, 7 to 9).map(::crossed))
        assertEquals(listOf(null, null, null, null), listOf(1 to 2, 1 to 6, 3 to 8, 5 to 5).map(::crossed))
    }

    private fun crossed(stroke: Pair<Int, Int>) = LockPad.between(stroke.first, stroke.second)
}
