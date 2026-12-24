package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import studio.engine.world.Item
import studio.engine.world.storyTime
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
        val last = prefix.lastOrNull { it.storyTime != null }
        if (last != null && last.seq > (previous?.seq ?: Int.MIN_VALUE)) previous = last
        val first = nextTimed(items, prefix.size)
        if (first != null && first.seq < (next?.seq ?: Int.MAX_VALUE)) next = first
    }

    private fun nextTimed(
        items: List<Item>,
        start: Int,
    ): Item? {
        for (index in start until items.size) {
            val item = items[index]
            if (item.storyTime != null) return item
        }
        return null
    }
}
