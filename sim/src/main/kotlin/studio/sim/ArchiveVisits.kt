package studio.sim

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext

internal const val LIVE_BOUNDARY = 0

/** The first scripted visit shows the archive's existing rows. They never become new deliveries. */
internal class ArchiveVisits(
    private val world: World,
) {
    private val seen = mutableSetOf<ThreadId>()

    fun open(context: Ctx): List<Item.Bubble> {
        val thread = (context as? OpContext.InThread)?.id ?: return emptyList()
        val items = world.threads[thread]?.items ?: return emptyList()
        if (items.isEmpty() || items.first().seq >= LIVE_BOUNDARY || !seen.add(thread)) return emptyList()
        if (world.cast.threads.none { it.id == thread && it.kind == ThreadKind.ARCHIVE }) return emptyList()
        return items.takeWhile { it.seq < LIVE_BOUNDARY }.filterIsInstance<Item.Bubble>()
    }
}
