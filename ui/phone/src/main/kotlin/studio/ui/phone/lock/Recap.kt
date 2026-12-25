package studio.ui.phone.lock

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.engine.director.Recap as DirectorRecap

private const val HISTORY = 3

internal data class RecapRow<C : Any>(
    val row: Arrival<C>,
    val earlier: Boolean,
)

@Immutable
internal data class Recap<C : Any>(
    val minute: StoryInstant?,
    val rows: PersistentList<RecapRow<C>>,
) {
    companion object {
        /** The caller owns the previous route and resumes it unchanged after unlocking. */
        fun <C : Any> after(
            awayMs: Long,
            minute: StoryInstant?,
            seen: List<Arrival<C>>,
            outstanding: Arrival<C>?,
        ): Recap<C>? = if (awayMs > DirectorRecap.RETURN_AFTER_MS) returning(minute, seen, outstanding) else null

        fun <C : Any> returning(
            minute: StoryInstant?,
            seen: List<Arrival<C>>,
            outstanding: Arrival<C>?,
        ): Recap<C> {
            val current = outstanding?.takeUnless { it.yourTurn }
            val earlier =
                seen
                    .asSequence()
                    .filterNot { it.yourTurn || it.seq == current?.seq }
                    .sortedByDescending { it.seq }
                    .distinctBy { it.seq }
                    .take(HISTORY)
                    .map { RecapRow(it, earlier = true) }
            val rows =
                buildList {
                    if (current != null) add(RecapRow(current, earlier = false))
                    addAll(earlier)
                }
            return Recap(minute, rows.toPersistentList())
        }
    }
}
