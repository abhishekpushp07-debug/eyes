package studio.surfaces.card

/** Elapsed time comes from the host. The pressed handle must survive the entire gesture. */
internal class HeavyChoice<Id : Any>(
    private val secondTap: Boolean,
) {
    private var pressed: Id? = null
    private var since: Long = INITIAL_MS
    var confirmation: Id? = null
        private set

    fun begin(
        id: Id,
        nowMs: Long,
    ) {
        if (secondTap) return
        pressed = id
        since = nowMs
    }

    fun progress(
        id: Id,
        nowMs: Long,
    ): Float {
        if (id != pressed || nowMs < since) return 0f
        return (nowMs - since).coerceAtMost(HOLD_MS).toFloat() / HOLD_MS
    }

    fun tick(
        id: Id,
        nowMs: Long,
        submit: (Id) -> Unit,
    ) {
        if (id == pressed && nowMs >= since && nowMs - since >= HOLD_MS) {
            cancel()
            submit(id)
        }
    }

    fun select(id: Id) {
        if (secondTap) confirmation = id
    }

    fun confirm(
        id: Id,
        submit: (Id) -> Unit,
    ) {
        if (id == confirmation) {
            cancel()
            submit(id)
        }
    }

    fun cancel() {
        pressed = null
        confirmation = null
    }

    companion object {
        const val HOLD_MS = 600L
        private const val INITIAL_MS = 0L
    }
}
