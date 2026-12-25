package studio.apps.chat.live

import androidx.compose.runtime.staticCompositionLocalOf
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ir.SysEvent

private const val BEGINNING = 0

internal val LocalSenderOrder = staticCompositionLocalOf<SenderOrder?> { null }

/** Give a sender one slot on joining. Leaving and rejoining must not recolor old messages. */
internal class SenderOrder(
    private val cast: Cast,
    private val thread: ThreadDef,
) {
    private val player = cast.contacts.firstOrNull { it.kind == ContactKind.ME }?.id
    private val slots = mutableMapOf<ContactId, Int>()

    operator fun get(id: ContactId): Int? = slots[id]

    fun include(
        items: List<Item>,
        start: Int = BEGINNING,
        earlier: List<HistoryItem> = emptyList(),
    ) {
        if (start == BEGINNING) {
            slots.clear()
            thread.members.forEach(::join)
            for (row in earlier) include(row.item)
        }
        for (index in start until items.size) include(items[index])
    }

    private fun include(item: Item) {
        when (item) {
            is Item.Pill -> include(item.event)
            is Item.Bubble -> join(item.from)
            else -> Unit
        }
    }

    private fun include(event: SysEvent) {
        val fields = event.fields
        when (event.kind) {
            "group.created" -> {
                fields["members"]?.split(',')?.forEach(::resolve)
                fields["who"]?.let(::resolve)
            }

            "group.added", "group.joined" -> {
                val name = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"]
                name?.let(::resolve)
            }
        }
    }

    private fun resolve(name: String) {
        val label = name.trim()
        val contact = cast.resolve(label) ?: cast.contacts.firstOrNull { it.id.value == label }
        contact?.let { join(it.id) }
    }

    private fun join(id: ContactId) {
        if (id != player && id !in slots) slots[id] = slots.size
    }
}
