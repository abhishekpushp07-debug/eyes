package studio.apps.chat

import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.ThreadKinds
import studio.engine.query.ConversationRow
import studio.engine.query.ThreadRow
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.director.Receipt as Delivery

// Explicit row counts and stamps are data for this example.
@Suppress("MagicNumber")
internal class ConversationCellsTest {
    private val app = AppId("chat")
    private val a = ThreadId("a")
    private val b = ThreadId("b")
    private val foreign = ThreadId("sms")
    private val plugin = ChatPlugin(app, ChatKind.CHAT, mapOf(a to app, b to app, foreign to AppId("messages")))
    private val cells = ConversationCells(plugin, ThreadKinds({ name, text -> "$name: $text" }, { it }))
    private val source = ThreadRow(a, "One", ThreadKind.CHAT, "Visible", 1, null, false, Delivery.READ)
    private val first = ConversationRow(source, null, "09:00", false, null, "Jo Carter", null)
    private val group = first.copy(row = source.copy(id = b, kind = ThreadKind.GROUP))

    @Test
    fun onlyHostedRowsAreShownAndOnlyCurrentPlayerPreviewsDrawTicks() {
        cells.update(listOf(first, group, first.copy(row = source.copy(id = foreign))))
        assertEquals(listOf(a, b), cells.order.value.map { it.id })
        val direct = cells.order.value.first()
        assertNull(direct.row.value.receipt)
        assertEquals(
            "Jo: Visible",
            cells.order.value
                .last()
                .row.value.preview,
        )
        val sent = first.copy(fromPlayer = true, previewReceipt = Delivery.READ)
        cells.update(listOf(group, sent))
        assertSame(direct, cells.order.value.last())
        assertEquals(Receipt.READ, direct.row.value.receipt)
    }

    @Test
    fun changingTypingPreservesTheEntireOrderAndBothRowObjects() {
        cells.update(listOf(first, group))
        val initial = cells.order.value
        val rows = initial.map { it.row.value }
        cells.update(listOf(first, group.copy(row = group.row.copy(typing = true))))
        assertSame(initial, cells.order.value)
        initial.forEachIndexed { index, cell -> assertSame(rows[index], cell.row.value) }
        assertTrue(initial.last().typing.value)
    }
}
