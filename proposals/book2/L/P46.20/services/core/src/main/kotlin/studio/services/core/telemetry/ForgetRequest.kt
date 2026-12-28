package studio.services.core.telemetry

interface ForgetSettings {
    var deletionPending: Boolean
}

// On the queue writer, the explicit deletion request survives withdrawal of either purpose.
class ForgetRequest(
    private val queue: BatchQueue,
    private val settings: ForgetSettings,
    private val online: () -> Boolean,
    private val delete: (Set<BatchId>) -> Boolean
) {
    val pending get() = settings.deletionPending
    private var busy = false

    fun request() {
        settings.deletionPending = true
        trigger()
    }

    fun trigger() {
        if (!pending || busy) return
        busy = true
        try {
            queue.clearPending()
            val ids = queue.remembered().toSet()
            if (ids.isNotEmpty()) {
                if (!online() || !delete(ids.toSet())) return
                queue.clearPending()
                queue.forget(ids)
            }
            settings.deletionPending = false
        } finally {
            busy = false
        }
    }
}
