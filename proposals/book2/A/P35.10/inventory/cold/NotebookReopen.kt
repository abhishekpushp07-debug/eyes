package studio.app.delivery

import studio.apps.ledger.book.NotebookInventory
import studio.services.core.delivery.UnitId
import studio.services.play.delivery.ForegroundAttempts

/** Shell bridge for an installed notebook after cold handover. One serialized writer, no pending receipts. */
internal class NotebookReopen(
    private val inventory: NotebookInventory,
    private val transport: ForegroundAttempts,
    private val writer: Any,
    expected: Map<UnitId, Long>,
) {
    private val files = expected.toMap()
    private val settled = InstallationReceipts<ForegroundAttempts.Dispatch>()
    private var selection: NotebookInventory.Selection? = null
    private var used = false

    private fun owns() = writer === transport.authority && transport.active == null &&
        transport.matchesPending(emptyList())

    /** One atomic snapshot of verified storage and a separate authoritative settled inventory. */
    class Scan(val verified: Map<UnitId, Long>, val uncharged: Map<UnitId, Long>)

    private fun matches(read: () -> Scan?): Boolean {
        if (!owns() || files.isEmpty()) return false
        val scan = read() ?: return false
        return scan.verified.keys == files.keys && scan.uncharged.keys == files.keys &&
            files.all { (id, expected) ->
                settled.generation(id, scan.verified[id], scan.uncharged[id]) == expected
            } && owns()
    }

    fun open(read: () -> Scan?): NotebookInventory.Selection? {
        if (used || !owns()) return null
        used = true
        selection = inventory.select { matches(read) }
        return selection
    }

    /** Recheck on publication and return. Only retire our own selection, even on a failed nested read. */
    fun current(read: () -> Scan?): Boolean {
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
