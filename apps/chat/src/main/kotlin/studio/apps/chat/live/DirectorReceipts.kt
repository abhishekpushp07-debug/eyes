package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.ThreadTicks
import studio.engine.director.DirectorState
import studio.kernel.ThreadId
import studio.engine.director.Receipt as SignalReceipt

private const val HISTORY = 0L
private const val FIRST_LIVE = 1L

/** Keep the director's immutable map and reveal boundary, never the rest of the conversation. */
internal class DirectorReceipts(
    state: DirectorState,
) {
    private val through = state.revealed.toLong()
    private val states = state.receipts

    fun matches(state: DirectorState): Boolean = state.receipts == states && state.revealed.toLong() == through

    /** Asked for own messages only. The old ones were read before the story began. */
    operator fun get(key: Long): Receipt? {
        if (key < HISTORY) return Receipt.READ
        if (key !in FIRST_LIVE..through) return null
        return when (states[key.toInt()]) {
            SignalReceipt.SENT -> Receipt.SENT
            SignalReceipt.DELIVERED -> Receipt.DELIVERED
            SignalReceipt.READ -> Receipt.READ
            null -> null
        }
    }
}

/** Tick animations should not block the collection of the next director frame. */
@Composable
internal fun rememberDirectorReceipts(
    playback: ChatPlayback,
    thread: ThreadId,
): Receipts {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val enabled = LocalChatSkin.current.ticks
    val receipts =
        remember(playback, thread, enabled) {
            val initial = if (enabled) playback.ticksNow(thread) else DirectorState()
            Receipts(ThreadTicks(), initial)
        }
    LaunchedEffect(lifecycle, receipts) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            playback.ticks(thread).collect { state ->
                if (!receipts.matches(state)) launch(start = CoroutineStart.UNDISPATCHED) { receipts.update(state) }
            }
        }
    }
    return receipts
}
