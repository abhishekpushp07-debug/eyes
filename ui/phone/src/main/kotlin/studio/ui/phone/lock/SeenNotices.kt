package studio.ui.phone.lock

import studio.engine.director.DirectorState
import studio.engine.director.NoticeKind
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticePrefix
import studio.ui.phone.notify.NoticeTarget
import studio.engine.director.Recap as DirectorRecap

/** Keep only rows actually shown during this playback, plus room for the current outstanding request. */
internal data class SeenNotices(
    private val recent: List<Arrival<NoticeTarget>> = emptyList(),
) {
    fun showed(rows: Collection<Arrival<NoticeTarget>>): SeenNotices {
        if (rows.isEmpty()) return this
        val latest = (recent + rows).associateBy { it.seq }.values.sortedByDescending { it.seq }
        return SeenNotices(latest.take(CAPACITY))
    }

    fun dismissBursts(sequences: Set<Long>): SeenNotices {
        if (sequences.isEmpty()) return this
        val remaining = recent.filterNot { (it.context as? NoticeTarget.DismissBurst)?.sequence?.toLong() in sequences }
        return SeenNotices(remaining)
    }

    /** The rows of the [page] that the engine asks for, as he saw them. */
    fun recap(
        page: DirectorRecap,
        state: DirectorState,
        source: DirectorNotices,
        minute: StoryInstant?,
        prefix: NoticePrefix? = null,
    ): Recap<NoticeTarget> {
        val waiting =
            page.lastNotices
                .lastOrNull { it.kind != NoticeKind.BURST }
                ?.let { source.arrival(it, state.revealed, deleted = prefix?.item(it) as? Item.Deleted) }
        return Recap.returning(minute, recent, waiting)
    }

    private companion object {
        const val CAPACITY = 4
    }
}
