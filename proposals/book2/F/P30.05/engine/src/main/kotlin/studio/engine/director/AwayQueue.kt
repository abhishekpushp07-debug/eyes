package studio.engine.director

import studio.kernel.StoryInstant
import studio.kernel.ThreadId

/** One departure in the director's immutable save. N is the ordinary notice type. */
internal class AwayQueue<N : Any> private constructor(
    val departure: Long,
    val pending: List<Due>,
    val returning: Boolean,
    val notices: List<N>,
) {
    sealed interface Action
    data class Reminder(val seq: Int) : Action
    data class External(val seq: Int, val part: Int) : Action

    /** Null means skip. Option zero selects the first option. The VM still owns resolution. */
    data class Deadline(val interaction: Int, val option: Int?) : Action

    data class Due(val order: Long, val at: StoryInstant, val action: Action)
    data class SceneEnds(val heldCount: Int) : SceneRun.Signal

    /** A change to in-hand at the same place and spot keeps the joined scene alive. */
    data class PhoneReturns(val heldCount: Int) : SceneRun.Signal
    data class Step<N : Any>(val queue: AwayQueue<N>, val signals: List<SceneRun.Signal>)

    data class Return<N : Any>(val departure: Long, val notices: List<N>) {
        val requestCue: Boolean get() = notices.isNotEmpty()
    }

    companion object {
        fun <N : Any> begin(departure: Long, overlapsRealTime: Boolean): AwayQueue<N>? =
            if (overlapsRealTime) null else AwayQueue(departure, emptyList(), false, emptyList())
    }

    /** Stable written positions coalesce timer retries without collapsing equal arrivals. */
    fun hold(captured: Long, due: Due): AwayQueue<N>? {
        if (captured != departure || returning || due.order < 0) return null
        val index = pending.binarySearchBy(due.order) { it.order }
        if (index >= 0) return takeIf { pending[index] == due }
        val items = buildList {
            addAll(pending)
            add(-index - 1, due)
        }
        return AwayQueue(departure, items, false, notices)
    }

    /** Use the committed prefix and the adjacent items on the selected branch. */
    fun step(
        revealed: Int,
        previous: SceneRun?,
        current: SceneRun,
        next: SceneRun?,
        thread: ThreadId?,
    ): Step<N>? {
        if (returning || current.mode != SceneRun.Phone.AWAY || thread != null) return null
        val signals = current.step(revealed, previous, next, null, null)
        val ends = signals.last() == SceneRun.SceneEnds
        if (!ends && next?.mode == SceneRun.Phone.AWAY) return Step(this, signals)
        val exit = buildList {
            addAll(signals)
            if (ends) removeAt(lastIndex)
            add(if (ends) SceneEnds(pending.size) else PhoneReturns(pending.size))
        }
        return Step(AwayQueue(departure, pending, true, notices), exit)
    }

    /** Commit the head's normal effects and this new save together, before any following item. */
    fun delivered(captured: Long, item: Due, produced: List<N>): AwayQueue<N>? {
        if (captured != departure || !returning || pending.firstOrNull() != item) return null
        val rest = buildList { addAll(pending.subList(1, pending.size)) }
        return AwayQueue(departure, rest, true, append(produced))
    }

    private fun append(items: List<N>): List<N> = buildList {
        addAll(notices)
        addAll(items)
    }

    /** The writer must compare and consume this exact save with the return before requesting its cue. */
    fun finish(
        captured: Long,
        following: List<N>,
        commit: (expected: AwayQueue<N>, result: Return<N>) -> Boolean,
    ): Return<N>? {
        if (captured != departure || !returning || pending.isNotEmpty()) return null
        val result = Return(departure, append(following))
        return result.takeIf { commit(this, result) }
    }
}
