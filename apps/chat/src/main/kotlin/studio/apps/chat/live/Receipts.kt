package studio.apps.chat.live

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickLayer
import studio.engine.director.DirectorState

/** No sound or haptic port. Only the keyed meta layer and an open message page observe receipt changes. */
@Stable
internal class Receipts(
    private val ticks: ThreadTicks,
    initial: DirectorState,
) {
    private val mounted = mutableMapOf<Long, TickLayer>()
    private var projection by mutableStateOf(DirectorReceipts(initial))

    /** The story gives no minute for these two states, so none is ever shown beside them. */
    fun status(key: Long): Receipt? = projection[key]

    /** A mounted row may precede a status publication, or briefly survive its removal on rewind. */
    fun observe(key: Long): TickLayer = ticks.replace(key, status(key)).also { mounted[key] = it }

    fun release(
        key: Long,
        layer: TickLayer,
    ) {
        if (mounted[key] !== layer) return
        mounted.remove(key)
        ticks.detach(key)
    }

    fun matches(state: DirectorState): Boolean = projection.matches(state)

    suspend fun update(state: DirectorState) {
        if (matches(state)) return
        val before = mounted.keys.associateWith(::status)
        projection = DirectorReceipts(state)
        coroutineScope {
            for ((key, previous) in before) {
                val next = status(key)
                if (next != previous) {
                    launch(start = CoroutineStart.UNDISPATCHED) { ticks.changed(key, next) }
                }
            }
        }
    }
}
