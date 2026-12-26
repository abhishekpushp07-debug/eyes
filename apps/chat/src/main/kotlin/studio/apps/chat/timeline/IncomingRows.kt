package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.ui.kit.tokens.MotionTokens

private const val START = 0
private const val UNSET = -1
private const val FINISH = 1f
private val travelOutsets = LayerOutsets(bottom = Arrival.TRAVEL_DP.dp)

/** Commit a batch only after its frame was applied. Retain a count, a reveal boundary and the burst clock. */
internal class ArrivalWindow {
    private var count = UNSET
    private var last: Int? = null
    private var queue = ArrivalQueue()

    private fun continues(rows: List<Item>): Boolean =
        count == START || (count > START && rows.getOrNull(count.dec())?.seq == last)

    fun prepare(
        rows: List<Item>,
        player: ContactId,
        visible: Boolean,
        now: Long,
    ): ArrivalBatch {
        val append = continues(rows)
        val next = if (append && visible) queue.fork() else ArrivalQueue()
        val incoming = mutableMapOf<Long, Arrival.Enter>()
        if (append && visible) {
            for (index in count until rows.size) {
                val bubble = rows[index] as? Item.Bubble ?: continue
                val arrival = next.reveal(now, visible = true, history = false, outgoing = bubble.from == player)
                if (arrival is Arrival.Enter) incoming[bubble.seq.toLong()] = arrival
            }
        }
        val end = rows.lastOrNull()?.seq
        val size = rows.size
        return ArrivalBatch(incoming) {
            count = size
            last = end
            queue = next
        }
    }
}

/** Only the five staggered entries need a layer. Existing rows keep their own original transition on append. */
@Stable
internal class ArrivalBatch(
    entries: Map<Long, Arrival.Enter>,
    val commit: () -> Unit,
) {
    private val entering = entries.toMap()

    operator fun get(key: Long): Arrival.Enter? = entering[key]
}

@Composable
internal fun arrivalLayer(
    batch: ArrivalBatch,
    key: Long,
    clock: () -> Long,
    content: @Composable (Modifier) -> Unit,
) {
    val entry = remember(key) { batch[key]?.takeIf { it.progress(clock()) < FINISH } }
    if (entry == null) {
        content(Modifier)
        return
    }
    val amount = remember(entry) { Animatable(entry.progress(clock())) }
    LaunchedEffect(entry) {
        val wait = entry.startsAtMs - clock()
        if (wait > START) delay(wait)
        amount.animateTo(FINISH, MotionTokens.timed(Arrival.DURATION_MS))
    }
    val layer =
        remember(amount) {
            Modifier.graphicsLayer {
                alpha = amount.value
                translationY = (FINISH - alpha) * Arrival.TRAVEL_DP.dp.toPx()
                // The fade buffer needs room below the settled row while the bubble rises.
                outsets = if (alpha < FINISH) travelOutsets else LayerOutsets.Zero
            }
        }
    content(layer)
}
