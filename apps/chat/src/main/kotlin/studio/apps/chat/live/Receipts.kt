package studio.apps.chat.live

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickLayer
import studio.engine.director.DirectorState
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
@Stable
internal class Receipts(
    private val ticks: ThreadTicks,
    initial: DirectorState? = null,
) {
    private val records = mutableMapOf<Long, ReceiptTimes>()
    private val attached = mutableSetOf<Long>()
    private val mounted = mutableMapOf<Long, TickLayer>()
    private var projection: DirectorReceipts? = initial?.let(::DirectorReceipts)
    private val previewState = mutableStateOf<Receipt?>(null)
    private var previewKey: Long? = null
    private var lastOutgoing: Long? = null
    val preview: State<Receipt?> get() = previewState

    fun showPreview(key: Long?) {
        previewKey = key
        previewState.value = key?.let(::status)
    }

    fun sent(
        key: Long,
        time: StoryInstant,
    ) {
        if (records.containsKey(key)) return
        records[key] = ReceiptTimes(time)
        lastOutgoing = key
        ticks.registered(key, status(key))
        if (key == previewKey) previewState.value = status(key)
    }

    fun info(key: Long): ReceiptTimes? {
        val record = records[key] ?: return null
        return when (status(key)) {
            Receipt.SENT -> record.copy(delivered = null, read = null)
            Receipt.DELIVERED -> record.copy(read = null)
            Receipt.READ -> record
            null -> null
        }
    }

    fun status(key: Long): Receipt? {
        val recorded = records[key] ?: return null
        val source = projection ?: return recorded.receipt
        return source[key]
    }

    fun attach(key: Long): TickLayer? {
        val current = status(key) ?: return null
        if (key in mounted) return null
        attached.add(key)
        return ticks.attach(key, current)
    }

    /** A mounted row may precede a status publication, or briefly survive its removal on rewind. */
    fun observe(key: Long): TickLayer {
        attached.add(key)
        return ticks.replace(key, status(key)).also { mounted[key] = it }
    }

    fun release(
        key: Long,
        layer: TickLayer,
    ) {
        if (mounted[key] !== layer) return
        mounted.remove(key)
        detach(key)
    }

    fun detach(key: Long) {
        if (key in mounted) return
        attached.remove(key)
        ticks.detach(key)
    }

    fun matches(state: DirectorState): Boolean = projection?.matches(state) == true

    /** Publish the preview before animating attached layers. No timestamp is inferred from a status. */
    suspend fun update(state: DirectorState) {
        if (matches(state)) return
        val before = attached.associateWith(::status)
        projection = DirectorReceipts(state)
        previewState.value = previewKey?.let(::status)
        coroutineScope {
            for ((key, previous) in before) {
                val next = status(key)
                if (next != previous) {
                    launch(start = CoroutineStart.UNDISPATCHED) { ticks.changed(key, next) }
                }
            }
        }
    }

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
        if (projection != null || next.receipt == old.receipt) return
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
