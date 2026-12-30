package studio.surfaces.cross

import studio.surfaces.ReadingA11y
import studio.surfaces.cross.GatherBoard.Answer
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.GatherBoard.Request

/** One per open journal. A projection contains only evidence the player can currently see. */
internal class GatherTray(private val journal: PickerJournal) {
    enum class Kind(val prefix: String) { MESSAGE("message"), PIN("pin"), ROW("row"), FILE("file") }
    data class Item(val kind: Kind, val id: String, val label: String) {
        val key get() = "${kind.prefix}:$id"
    }
    class Projection(val accepts: Set<Kind>, val revealed: List<Item>)
    class Choice(val kind: Kind, val label: String, val begin: () -> Attachment?)
    class Attachment(val key: String)

    private val board = journal.board
    private var available = emptyMap<String, Item>()

    fun replace(read: () -> Projection?): Boolean {
        val ticket = board.prepare() ?: return false
        return board.installChecked(ticket) { current ->
            val source = read() ?: return@installChecked null
            // Null withdraws the source. An interrupted copy only abandons this lookup.
            val rows = source.revealed.copyWhileCurrent(current) {
                it.kind in source.accepts && it.id.isNotBlank()
            } ?: return@installChecked emptyList()
            val groups = rows.groupBy(Item::key)
            available = buildMap {
                for ((key, items) in groups) {
                    val item = items.singleOrNull() ?: continue
                    if (item.label.isNotBlank()) put(key, item)
                }
            }
            available.keys.toList()
        }
    }

    inner class View {
        private val reader = ReadingA11y(board)
        private var displayed: Any? = null

        fun dispose() = reader.dispose()

        fun rebuild(unavailable: String, count: (Int) -> String, send: (Identity, Answer<String>) -> Boolean) =
            reader.gather({ available[it]?.label ?: unavailable }, count) { answer ->
                send(checkNotNull(journal.submission), answer)
            }

        /** Rebuilding this tray retires every previous row, even if the projection is equal. */
        fun choices(request: Request): List<Choice>? {
            val keys = reader.choices(request) ?: return null
            val visit = Any()
            displayed = visit
            return keys.map { key ->
                val shown = available[key] ?: return null
                Choice(shown.kind, shown.label) {
                    if (displayed !== visit) null else reader.beginUse(request, key) { eligible ->
                        if (eligible() && displayed === visit && available[key] == shown) Attachment(key) else null
                    }
                }
            }
        }
    }
}
