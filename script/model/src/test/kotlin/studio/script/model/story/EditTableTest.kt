package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class EditTableTest {
    private val said = Op.Say(ContactId("ann"), Body.Text("Closing shift"))
    private val edited = Op.Sys(SysEvent("msg.edited", mapOf("text" to "Early shift")))
    private val deleted = Op.Sys(SysEvent("msg.deleted"))
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(ThreadId("desk"))),
            said,
            edited,
            deleted,
            Op.Enter(OpContext.InThread(ThreadId("yard"))),
            said,
            edited,
            Op.Sys(SysEvent("msg.edited")),
        )

    private fun only(vararg edits: Edit) = EditTable(edits.toList()).problems(ops).single().message

    @Test
    fun theRowsComeBackEqualAndAnEpisodeWithoutThemHasNone() {
        val table = EditTable(listOf(Edit(2, 1), Edit(3, 1), Edit(6, 5)))
        assertEquals(table, EditTable.read(table.encode()).getOrNull())
        assertTrue(table.problems(ops).isEmpty())
        assertEquals(EditTable(), EditTable.read(null).getOrNull())
        assertNull(EditTable.read(JsonObject(mapOf("edits" to JsonPrimitive(1)))).getOrNull())
    }

    @Test
    fun everyRowThatCannotStandIsRefusedOnItsOwn() {
        assertEquals("Line 2 changes two messages", only(Edit(2, 1), Edit(2, -4)))
        assertEquals("Line 1 must be 'msg.edited' or 'msg.deleted'", only(Edit(1, 5)))
        assertEquals("Line 9 must be 'msg.edited' or 'msg.deleted'", only(Edit(9, 5)))
        assertEquals("Line 7 brings no new words", only(Edit(7, 5)))
        assertEquals("Line 3 must change a message, not line 2", only(Edit(3, 2)))
        assertEquals("Line 2 changes line 5, which comes later", only(Edit(2, 5)))
        assertEquals("Line 6 changes line 1 of another thread", only(Edit(6, 1)))
    }
}
