package studio.ui.phone.lock

import studio.engine.director.DirectorState
import studio.engine.director.NoticeKind
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticePrefix
import studio.ui.phone.notify.NoticeTarget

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

    fun recap(
        state: DirectorState,
        source: DirectorNotices,
        awayMs: Long,
        minute: StoryInstant,
        prefix: NoticePrefix? = null,
    ): Recap<NoticeTarget>? {
        val recap = state.recap ?: return null
        val waiting =
            recap.lastNotices
                .lastOrNull { it.kind != NoticeKind.BURST }
                ?.let { source.arrival(it, state.revealed, deleted = prefix?.item(it) as? Item.Deleted) }
        return Recap.after(awayMs, minute, recent, waiting)
    }

    private companion object {
        const val CAPACITY = 4
    }
}
