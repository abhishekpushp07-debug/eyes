package studio.surfaces.tool

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.query.recordedToolMisses
import studio.engine.session.SessionState
import studio.engine.session.TitleSession

/** The session owns list eligibility. Combine its durable counts with this playback's local attempts only. */
internal class MissPolicy(
    private val owner: TitleSession,
) {
    private val playback = owner.state.value.playback
    private val local = mutableStateMapOf<Int, Int>()
    private val rates = mutableMapOf<Int, Int>()

    /** One playback only. Local misses never enter the story journal or include a search term. */
    fun statistics(frame: SessionState): PersistentMap<Int, Int> {
        if (owner.state.value !== frame || frame.playback != playback) return persistentMapOf()
        val counts = frame.recordedToolMisses().builder()
        for ((index, count) in local) {
            val saved = counts[index] ?: ZERO
            counts[index] = saved + minOf(Int.MAX_VALUE - saved, count)
        }
        return counts.build()
    }

    /** Miss penalties for the writer. Free attempts never change the story or create a cost entry. */
    fun costs(frame: SessionState): PersistentMap<Int, Long> {
        val result = persistentMapOf<Int, Long>().builder()
        for ((index, count) in statistics(frame)) {
            val rate = rates[index] ?: frame.toolMissCost(index)
            if (rate > ZERO) result[index] = rate.toLong() * count
        }
        return result.build()
    }

    fun record(
        frame: SessionState,
        index: Int,
        count: Int,
    ) {
        if (index !in rates) rates[index] = frame.toolMissCost(index)
        local[index] = count
    }

    fun next(
        frame: SessionState,
        index: Int,
    ): Int {
        val previous = local[index] ?: ZERO
        val count = if (previous == Int.MAX_VALUE) previous else previous.inc()
        record(frame, index, count)
        return count
    }

    fun hasMiss(index: Int): Boolean = local.containsKey(index)
}

private const val ZERO = 0
