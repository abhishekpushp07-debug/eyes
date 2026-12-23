package studio.surfaces.cross

internal class EvidenceRequest(
    val slot: Int,
    val revision: Long,
)

/** A pending picker has no path to engine submission. The board is the sole commit point. */
internal class EvidenceGather<T : Any>(
    private val row: OrderRow<T>,
) {
    var waiting: EvidenceRequest? = null
        private set

    fun find(slot: Int): Boolean {
        if (!row.canEdit(slot)) return false
        waiting = EvidenceRequest(slot, row.revision)
        return true
    }

    fun attach(
        request: EvidenceRequest,
        item: T,
    ): Boolean {
        if (waiting !== request) return false
        waiting = null
        return row.revision == request.revision && row.set(request.slot, item)
    }

    fun cancel() {
        waiting = null
    }
}
