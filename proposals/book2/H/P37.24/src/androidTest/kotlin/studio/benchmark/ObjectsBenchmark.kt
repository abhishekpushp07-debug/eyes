package studio.benchmark

/** Reduce one captured trace off the measured path. All intervals use monotonic nanoseconds. */
internal object ObjectsBenchmark {
    private const val SECOND = 1_000_000_000L
    private const val MINUTE = 60 * SECOND
    private const val MINUTES = 10

    data class Switch(val readyNs: Long, val requestNs: Long, val firstOtherFrameNs: Long)
    data class Frame(val endNs: Long, val durationNs: Long)
    enum class Action { LIMIT, STILLS }
    data class Heat(val elapsedNs: Long, val status: Int?, val applied: Action? = null)
    data class Memory(val oneBytes: Long, val pairBytes: Long, val closedBytes: Long)

    data class Minute(
        val number: Int,
        val frames: Int,
        val p50Ns: Long?,
        val p95Ns: Long?,
        val worstNs: Long?,
        val heat: List<Heat>
    )

    data class Report(val switchNs: List<Long>, val minutes: List<Minute>, val added: Memory) {
        val lateSwitches = switchNs.count { it > 120_000_000L }
    }

    fun reduce(
        switches: List<Switch>,
        lightNs: Long,
        linkedNs: Long,
        orbitNs: Long,
        frames: Sequence<Frame>,
        heat: List<Heat>,
        baselineBytes: Long,
        memory: Memory
    ): Report {
        require(switches.size == 10)
        var last = 0L
        val timings = switches.map { (ready, request, first) ->
            require(ready in 0..request && request >= last && first > request)
            last = first
            first - request
        }
        require(lightNs >= 5 * SECOND && linkedNs >= 10 * SECOND && orbitNs >= MINUTES * MINUTE)

        // Bucket by completion. A frame ending exactly at 600 s belongs to minute ten.
        fun bucket(ns: Long) = ((ns.coerceAtLeast(1) - 1) / MINUTE).toInt()
        val durations = List(MINUTES) { mutableListOf<Long>() }
        last = 0L
        for ((end, duration) in frames) {
            require(end > last && end <= MINUTES * MINUTE && duration in 1..end)
            durations[bucket(end)] += duration
            last = end
        }

        val readings = List(MINUTES) { mutableListOf<Heat>() }
        last = 0L
        for (sample in heat) {
            require(sample.elapsedNs in last..MINUTES * MINUTE)
            require(sample.status == null || sample.status >= 0)
            readings[bucket(sample.elapsedNs)] += sample
            last = sample.elapsedNs
        }
        val minutes = durations.mapIndexed { index, values ->
            require(readings[index].isNotEmpty()) { "Missing thermal sample in minute ${index + 1}" }
            values.sort()
            fun rank(percent: Long) = values.getOrNull(((values.size * percent - 1) / 100).toInt())
            Minute(index + 1, values.size, rank(50), rank(95), values.lastOrNull(), readings[index])
        }

        require(baselineBytes >= 0)
        fun delta(bytes: Long): Long {
            require(bytes >= 0)
            return bytes - baselineBytes
        }
        val added = Memory(delta(memory.oneBytes), delta(memory.pairBytes), delta(memory.closedBytes))
        return Report(timings, minutes, added)
    }
}
