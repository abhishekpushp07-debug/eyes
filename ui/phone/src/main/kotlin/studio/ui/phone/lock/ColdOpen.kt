package studio.ui.phone.lock

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup

private const val FADE_MS = 600L
private const val FIRST = 1

/** The director owns the initial gap, wait, burst exception and nudge delay. */
@Immutable
internal data class ColdOpen<C : Any>(
    val firstMinute: StoryInstant?,
    val rows: PersistentList<NoticeGroup<C>> = persistentListOf(),
    val nudged: Boolean = false,
    val opened: C? = null,
    val openingDay: StoryDate? = null,
) {
    val screen: LockScreen<C> get() = LockScreen(firstMinute, rows, openingDay = openingDay)

    fun alpha(elapsedMs: Long): Float = elapsedMs.coerceIn(ZERO, FADE_MS).toFloat() / FADE_MS

    fun arrive(
        arrival: Arrival<C>,
        burst: Boolean = false,
    ): OpeningStep<C> {
        if (opened != null || (rows.isNotEmpty() && !burst)) return OpeningStep(this)
        if (rows.any { it.newest.seq >= arrival.seq }) return OpeningStep(this)
        val previous = rows.firstOrNull { it.newest.context == arrival.context }
        val group = NoticeGroup(arrival, previous?.count?.inc() ?: FIRST)
        val updated = listOf(group) + rows.filterNot { it == previous }
        return OpeningStep(copy(rows = updated.toPersistentList()), cue = arrival)
    }

    fun nudge(): OpeningStep<C> {
        if (nudged || opened != null || rows.isEmpty()) return OpeningStep(this)
        return OpeningStep(copy(nudged = true), pulse = rows.first().newest.seq)
    }

    fun tap(seq: Long): OpeningStep<C> {
        if (opened != null) return OpeningStep(this)
        val target = rows.firstOrNull { it.newest.seq == seq }?.newest?.context ?: return OpeningStep(this)
        return OpeningStep(copy(opened = target), routeAndFocus = target)
    }

    private companion object {
        const val ZERO = 0L
    }
}

internal data class OpeningStep<C : Any>(
    val state: ColdOpen<C>,
    val cue: Arrival<C>? = null,
    val pulse: Long? = null,
    val routeAndFocus: C? = null,
)
