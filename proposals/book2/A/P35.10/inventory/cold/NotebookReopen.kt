package studio.app.delivery

import studio.apps.ledger.book.NotebookInventory
import studio.services.core.delivery.UnitId
import studio.services.play.delivery.ForegroundAttempts

/** Shell bridge for an installed notebook after cold handover. One serialized writer, no pending receipts. */
internal class NotebookReopen(
    private val inventory: NotebookInventory,
    private val transport: ForegroundAttempts,
    private val writer: Any,
    private val session: Session,
    private val live: () -> Session?,
    expected: Map<UnitId, Long>,
) {
    class Session(val client: Any, val owner: SettledGenerations)

    private val files = expected.toMap()
    private val settled = InstallationReceipts<ForegroundAttempts.Dispatch>(session.owner)
    private var selection: NotebookInventory.Selection? = null
    private var used = false

    private fun owns(): Boolean {
        val current = live() ?: return false
        return current.client === session.client && current.owner === settled.owner &&
            writer === transport.authority && transport.active == null && transport.matchesPending(emptyList())
    }

    /** Read physical generations after verification. Only the independent settlement owner can attest them. */
    private fun matches(read: () -> Map<UnitId, Long>?): Boolean {
        if (!owns() || files.isEmpty()) return false
        val scan = read() ?: return false
        return scan.keys == files.keys && files.all { (id, expected) ->
            settled.generation(id, scan[id]) == expected
        } && owns()
    }

    fun open(read: () -> Map<UnitId, Long>?): NotebookInventory.Selection? {
        if (used) return null
        used = true
        if (!owns()) return null
        selection = inventory.select { matches(read) }
        return selection
    }

    /** Recheck on publication and return. Only retire our own selection, even on a failed nested read. */
    fun current(read: () -> Map<UnitId, Long>?): Boolean {
        val selected = selection ?: return false
        if (!inventory.current(selected)) return false
        var valid = false
        try {
            valid = matches(read) && inventory.current(selected)
            return valid
        } finally {
            if (!valid && inventory.current(selected)) inventory.withdraw()
        }
    }
}
