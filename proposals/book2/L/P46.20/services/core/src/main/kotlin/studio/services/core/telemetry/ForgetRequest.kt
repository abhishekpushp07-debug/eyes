package studio.services.core.telemetry

// One settings authority per app. Persist only deletionPending, never the in-flight guard.
abstract class ForgetSettings {
    abstract var deletionPending: Boolean
    internal var deleting = false
    internal open fun beforePurge() = Unit
}

// Open before producers. A failed marker write blocks this process until the request is retried.
class JournaledForgetSettings(
    read: () -> Boolean,
    private val replace: (Boolean) -> Unit
) : ForgetSettings() {
    private var needsWrite = false
    override var deletionPending = read()
        set(value) {
            if (value) {
                field = true
                needsWrite = true
            }
            replace(value)
            needsWrite = false
            field = value
        }

    internal override fun beforePurge() {
        if (needsWrite) deletionPending = true
    }

    fun queue(file: QueueFile, day: () -> Int) = BatchQueue(file, { deletionPending }, day)
}

// Compact {"ids":[...]} takes 9 bytes plus 35 per quoted 128-bit hex id including separators.
private const val MAX_IDS = (32_768 - 9) / 35

/** Encode one confirmed selection for the collector's deletion endpoint. */
fun encodeDeletion(ids: Set<BatchId>): ByteArray {
    require(ids.size in 1..MAX_IDS)
    fun hex(value: Long) = value.toULong().toString(16).padStart(16, '0')
    return ids.joinToString(",", "{\"ids\":[", "]}") {
        "\"${hex(it.high)}${hex(it.low)}\""
    }.encodeToByteArray()
}

// On the queue writer, the explicit deletion request survives withdrawal of either purpose.
class ForgetRequest(
    private val queue: BatchQueue,
    private val settings: ForgetSettings,
    private val online: () -> Boolean,
    private val delete: (Set<BatchId>) -> Boolean
) {
    val pending get() = settings.deletionPending

    fun request() {
        settings.deletionPending = true
        trigger()
    }

    fun trigger() {
        if (!pending || settings.deleting) return
        settings.deleting = true
        try {
            settings.beforePurge()
            queue.clearPending()
            val requested = queue.remembered().toMutableSet()
            while (requested.isNotEmpty()) {
                if (!online()) return
                // Another chunk can cross a retention boundary. Exclude late arrivals from this request.
                val ids = queue.remembered().asSequence().filter { it in requested }.take(MAX_IDS).toSet()
                if (ids.isEmpty()) break
                if (!delete(ids.toSet())) return
                queue.forget(ids)
                requested.removeAll(ids)
            }
            queue.clearPending()
            settings.deletionPending = false
        } finally {
            settings.deleting = false
        }
    }
}
