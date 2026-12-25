package studio.render.fx.watch

import java.util.LinkedHashMap
import kotlin.math.ceil

public data class FrameTag(
    val screen: String,
    val surface: String?,
)

public data class Percentiles(
    val p50Ns: Long,
    val p95Ns: Long,
    val worstNs: Long,
)

public data class FrameSummary(
    val count: Int,
    val overOne: Int,
    val overTwo: Int,
    val overFour: Int,
    val times: Percentiles,
)

/** Feed serially from the frame metrics worker. Snapshot allocations happen only on a debug query. */
public class FrameWatch {
    private class Ring {
        val times = LongArray(CAPACITY)
        val budgets = LongArray(CAPACITY)
        var count = NONE
        var next = NONE

        fun add(
            time: Long,
            budget: Long,
        ) {
            times[next] = time
            budgets[next] = budget
            next = next.inc() % CAPACITY
            if (count < CAPACITY) count++
        }

        fun summary(): FrameSummary {
            val sorted = times.copyOf(count).apply { sort() }

            fun over(multiple: Int) = sorted.indices.count { times[it].toDouble() > budgets[it].toDouble() * multiple }

            fun percentile(fraction: Double) = sorted[ceil(count * fraction).toInt().dec()]
            val p = Percentiles(percentile(MEDIAN), percentile(P95), sorted.last())
            return FrameSummary(count, over(ONCE), over(TWICE), over(FOUR), p)
        }
    }

    private class Bucket(
        val atMs: Long,
    ) {
        var total = EMPTY
        var late = EMPTY
    }

    // Retain the most recently used states. Recycle evicted storage on navigation.
    private val rings = LinkedHashMap<FrameTag, Ring>(MAX_STATES, LOAD_FACTOR, true)
    private val recent = ArrayDeque<Bucket>()
    private var total = EMPTY
    private var late = EMPTY

    private fun ringFor(tag: FrameTag): Ring {
        rings[tag]?.let { return it }
        val next =
            if (rings.size < MAX_STATES) {
                Ring()
            } else {
                val iterator = rings.values.iterator()
                val oldest = iterator.next()
                iterator.remove()
                oldest.count = NONE
                oldest.next = NONE
                oldest
            }
        rings[tag] = next
        return next
    }

    @Synchronized
    public fun record(
        tag: FrameTag,
        atMs: Long,
        frameNs: Long,
        budgetNs: Long,
    ) {
        if (frameNs < NONE || budgetNs <= NONE) return
        if (recent.isNotEmpty() && atMs < recent.last().atMs) return
        ringFor(tag).add(frameNs, budgetNs)
        expire(atMs)
        if (recent.lastOrNull()?.atMs != atMs) recent.addLast(Bucket(atMs))
        val bucket = recent.last()
        bucket.total++
        total++
        if (frameNs > budgetNs) {
            bucket.late++
            late++
        }
    }

    @Synchronized
    public fun summary(tag: FrameTag): FrameSummary? = rings[tag]?.summary()

    @Synchronized
    public fun jankRatio(nowMs: Long): Double {
        expire(nowMs)
        return if (recent.isEmpty()) CLEAN else late.toDouble() / total
    }

    private fun expire(nowMs: Long) {
        while (recent.isNotEmpty() && nowMs - recent.first().atMs >= WINDOW_MS) {
            val bucket = recent.removeFirst()
            late -= bucket.late
            total -= bucket.total
        }
    }

    private companion object {
        const val MAX_STATES = 32
        const val LOAD_FACTOR = 0.75f
        const val EMPTY = 0L
        const val CAPACITY = 600
        const val WINDOW_MS = 3000L
        const val NONE = 0
        const val ONCE = 1
        const val TWICE = 2
        const val FOUR = 4
        const val CLEAN = 0.0
        const val MEDIAN = 0.50
        const val P95 = 0.95
    }
}
