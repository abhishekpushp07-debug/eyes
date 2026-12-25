package studio.apps.chat.media

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import studio.engine.world.Item

internal const val RIDE_SHARE = "ride.shared"
internal const val RIDE_UPDATE = "ride.update"
private const val FIRST = 0

/** Follow each reveal once. Rebuild after a rewind or replacement, even for a structurally equal history. */
internal class RevealedRides {
    private val cards = mutableStateMapOf<Int, State<RideCard>>()
    private val updates = mutableStateMapOf<Int, Item.Pill>()
    private var consumed = FIRST
    private var last: Item? = null
    private var rows = fresh()

    private fun fresh() = RideRows { _, _ -> } // The phone already emits a notice for the update event.

    fun card(share: Item.Pill): State<RideCard>? = cards[share.seq]

    fun updated(item: Item.Pill): Boolean = updates[item.seq] === item

    fun consume(items: List<Item>) {
        if (consumed > FIRST && items.getOrNull(consumed.dec()) !== last) {
            consumed = FIRST
            rows = fresh()
            cards.clear()
            updates.clear()
        }
        while (consumed < items.size) {
            val item = items[consumed++]
            if (item is Item.Pill) observe(item)
        }
        last = items.lastOrNull()
    }

    private fun observe(item: Item.Pill) {
        val event = item.event
        val sender = event.fields["who"] ?: return
        val status = event.fields["status"] ?: return
        val line =
            RideStatus(
                item.seq.toLong(),
                item.at
                    ?.clock
                    ?.format()
                    .orEmpty(),
                status,
            )
        when (event.kind) {
            RIDE_SHARE -> {
                rows.share(sender, line)?.let { cards[item.seq] = it }
            }

            RIDE_UPDATE -> {
                if (sender.isNotBlank() && status.isNotBlank() && rows.update(sender, line)) updates[item.seq] = item
            }
        }
    }
}
