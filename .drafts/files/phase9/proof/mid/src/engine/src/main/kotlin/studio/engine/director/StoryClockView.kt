package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ThreadKind

internal data class StoryClockView(
    val clock: StoryInstant?,
    val nextTimed: StoryInstant?,
)

/** Inspect only the two sides of each reveal boundary. Archive dates are never phone time. */
internal fun RevealedWorld.clockView(): StoryClockView {
    val bounds = TimedBoundary(revealed)
    for ((id, thread) in raw.threads) {
        if (raw.cast.threads.any { it.id == id && it.kind == ThreadKind.ARCHIVE }) continue
        bounds.include(thread.items)
    }
    for (items in raw.timelines.values) bounds.include(items)
    return StoryClockView(bounds.previous?.at, bounds.next?.at)
}

private class TimedBoundary(
    private val revealed: Int,
) {
    var previous: Item? = null
    var next: Item? = null

    fun include(items: PersistentList<Item>) {
        if (items.isEmpty()) return
        val prefix = ItemsPrefix(items, revealed)
        for (index in prefix.indices.reversed()) {
            val item = items[index]
            if (item.seq <= (previous?.seq ?: Int.MIN_VALUE)) break
            if (item.at != null) {
                previous = item
                break
            }
        }
        for (index in prefix.size until items.size) {
            val item = items[index]
            if (item.seq >= (next?.seq ?: Int.MAX_VALUE)) break
            if (item.at != null) {
                next = item
                break
            }
        }
    }
}
