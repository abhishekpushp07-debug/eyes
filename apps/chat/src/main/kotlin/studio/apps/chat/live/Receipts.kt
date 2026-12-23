package studio.apps.chat.live

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickLayer
import studio.kernel.StoryInstant

internal data class ReceiptTimes(
    val sent: StoryInstant,
    val delivered: StoryInstant? = null,
    val read: StoryInstant? = null,
) {
    val receipt: Receipt
        get() =
            when {
                read != null -> Receipt.READ
                delivered != null -> Receipt.DELIVERED
                else -> Receipt.SENT
            }
}

/** No sound or haptic port. Only the keyed meta layer and current list preview observe receipt changes. */
internal class Receipts(
    private val ticks: ThreadTicks,
) {
    private val records = mutableMapOf<Long, ReceiptTimes>()
    private val previewState = mutableStateOf<Receipt?>(null)
    private var previewKey: Long? = null
    private var lastOutgoing: Long? = null
    val preview: State<Receipt?> get() = previewState

    fun showPreview(key: Long?) {
        previewKey = key
        previewState.value = records[key]?.receipt
    }

    fun sent(
        key: Long,
        time: StoryInstant,
    ) {
        if (records.containsKey(key)) return
        records[key] = ReceiptTimes(time)
        lastOutgoing = key
        if (key == previewKey) previewState.value = Receipt.SENT
    }

    fun info(key: Long): ReceiptTimes? = records[key]

    fun attach(key: Long): TickLayer? = records[key]?.let { ticks.attach(key, it.receipt) }

    fun detach(key: Long) = ticks.detach(key)

    suspend fun groupReply(time: StoryInstant) {
        val key = lastOutgoing ?: return
        update(key, Receipt.READ, time)
    }

    suspend fun update(
        key: Long,
        receipt: Receipt,
        time: StoryInstant,
    ) {
        val old = records[key] ?: return
        if (time < old.sent) return
        val next = old.record(receipt, time)
        if (old == next) return
        records[key] = next
        if (next.receipt == old.receipt) return
        if (previewKey == key) previewState.value = next.receipt
        ticks.changed(key, next.receipt)
    }
}

private fun ReceiptTimes.record(
    receipt: Receipt,
    time: StoryInstant,
): ReceiptTimes =
    when (receipt) {
        Receipt.SENT -> this
        Receipt.DELIVERED -> copy(delivered = delivered ?: time.takeIf { read == null || it <= read })
        Receipt.READ -> copy(read = read ?: time.takeIf { delivered == null || it >= delivered })
    }
