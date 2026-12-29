package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.PhoneId
import studio.script.model.story.LockPad.Kind.DIGITS
import studio.script.model.story.LockPad.Kind.PATTERN
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class LockDefTest {
    private val phone = LockDef.Door.Phone(PhoneId("found"))
    private val lock = LockDef("glass", LockPad(DIGITS, 4, listOf(9, 0, 4, 1)), 5, phone, ask = 12)
    private val drawer =
        LockDef("drawer", LockPad(PATTERN, 5, emptyList()), 4, LockDef.Door.Folder("trips"), ask = 30)

    private fun json(table: LockTable) = LockTable.TABLE.encode(table)

    private fun read(table: JsonObject) = LockTable.TABLE.decode(table)

    private fun fault(change: LockDef.() -> LockDef) = LockTable(listOf(lock.change())).fault()

    @Test
    fun `locks survive the wire and are found by their question`() {
        val table = LockTable(listOf(lock, drawer, lock.copy(id = "box", before = LockDef.Door.Album("old"), ask = 40)))
        assertNull(table.fault())
        assertEquals(table, read(json(table)))
        assertEquals(drawer, table.at(30))
        assertNull(table.at(31))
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
        assertEquals("minutes must be 1 or more, not 0: a free guess is no lock", fault { copy(minutes = 0) })
        assertEquals("length must be 4 to 9, not 3", fault { copy(pad = LockPad(DIGITS, 3, emptyList())) })
        assertEquals("marks holds 5 keys for a code of 4", fault { copy(pad = LockPad(DIGITS, 4, (1..5).toList())) })
        assertEquals("marks holds 10, but the keys of digits are 0 to 9", fault { glass(DIGITS, 4, 10) })
        assertEquals("marks holds 0, but the keys of pattern are 1 to 9", fault { glass(PATTERN, 4, 0, 1, 2, 3) })
        val twice = "marks names dot 2 twice, but a finger passes each dot once"
        assertEquals(twice, fault { glass(PATTERN, 4, 1, 2, 2, 3) })
        assertEquals("marks must name all 4 dots of the pattern or none, not 3", fault { glass(PATTERN, 4, 1, 2, 3) })
        assertNull(fault { glass(DIGITS, 4, 1, 1, 2) })
        assertEquals("two locks are called glass", LockTable(listOf(lock, drawer.copy(id = "glass"))).fault())
        assertEquals("one question asks about two locks", LockTable(listOf(lock, drawer.copy(ask = 12))).fault())
        assertNotNull(LockTable(listOf(lock, drawer.copy(before = phone))).fault())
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
