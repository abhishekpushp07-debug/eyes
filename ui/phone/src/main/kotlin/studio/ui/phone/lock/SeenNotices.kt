package studio.ui.phone.lock

import studio.engine.director.DirectorState
import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.DirectorNotices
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

    fun recap(
        state: DirectorState,
        source: DirectorNotices,
        awayMs: Long,
        minute: StoryInstant,
    ): Recap<NoticeTarget>? {
        val recap = state.recap ?: return null
        val waiting = recap.lastNotices.lastOrNull()?.let { source.arrival(it, state.revealed) }
        return Recap.after(awayMs, minute, recent, waiting)
    }

    private companion object {
        const val CAPACITY = 4
    }
}
