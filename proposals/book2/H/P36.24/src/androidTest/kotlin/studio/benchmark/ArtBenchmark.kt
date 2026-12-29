package studio.benchmark

/** One run on one device. Reduce after capture, outside the measured path. */
internal object ArtBenchmark {
    enum class Step { SCROLL, OPEN, PAN_AT_3X, TILT, COMPARE }
    enum class Depth { ACTIVE, SHED_SMOOTH, SHED_JUMP, SHED_UNREVIEWED, POLICY_2D }

    data class Budget(val imageBytes: Long, val frameNs: Long, val chatPercentileNs: Map<Int, Long>)

    data class Bubble(
        val slot: Int,
        val longEdgePx: Int,
        val encodedBytes: Int,
        val bubbleFrame: Long,
        val previewFrame: Long,
        val bubbleNs: Long,
        val firstDecodedDrawNs: Long
    )

    /** Peak from all allocation events during the step, including bytes held on entry. */
    data class Capture(val step: Step, val framesNs: List<Long>, val peakImageBytes: Long)

    data class Delay(val previewFrames: Long, val decodedNs: Long) {
        val previewLate = previewFrames > 1
        val decodeLate = decodedNs > 120_000_000L
    }

    data class Timing(val frames: Int, val p95Ns: Long, val worstNs: Long, val overBudget: Int)

    data class Report(
        val bubbles: List<Delay>,
        val encodedBytes: IntRange,
        val timing: Map<Step, Timing>,
        val chatPercentilesNs: Map<Int, Long>,
        val missedChatPercentiles: Set<Int>,
        val peakImageBytes: Long,
        val withinImageBudget: Boolean,
        val depth: Depth
    ) {
        // A policy veto cannot demonstrate depth performance. A shed needs a visual check.
        val depthWithinBudget: Boolean? = when (depth) {
            Depth.ACTIVE -> timing.getValue(Step.TILT).overBudget == 0
            Depth.SHED_SMOOTH -> true
            Depth.SHED_JUMP -> false
            Depth.SHED_UNREVIEWED, Depth.POLICY_2D -> null
        }
    }

    fun reduce(bubbles: List<Bubble>, steps: List<Capture>, budget: Budget, depth: Depth): Report {
        require(budget.frameNs > 0 && budget.imageBytes > 0 && budget.chatPercentileNs.isNotEmpty())
        require(budget.chatPercentileNs.all { (p, limit) -> p in 1..100 && limit > 0 })
        require(bubbles.size == 12)
        val delays = bubbles.mapIndexed { index, b ->
            require(b.slot == index && b.longEdgePx == 2048 && b.encodedBytes in 1..450_000)
            require(b.bubbleFrame in 0..b.previewFrame && b.bubbleNs in 0..b.firstDecodedDrawNs)
            if (index > 0) {
                val last = bubbles[index - 1]
                require(b.bubbleFrame >= last.bubbleFrame && b.bubbleNs >= last.bubbleNs)
            }
            Delay(b.previewFrame - b.bubbleFrame, b.firstDecodedDrawNs - b.bubbleNs)
        }

        require(steps.map { it.step } == Step.entries)
        val chat = mutableMapOf<Int, Long>()
        val timing = steps.associate { (step, frames, peak) ->
            require(peak > 0 && frames.isNotEmpty() && frames.all { it > 0 })
            val sorted = frames.sorted()
            fun percentile(p: Int) = sorted[((p.toLong() * sorted.size - 1) / 100).toInt()]
            if (step == Step.SCROLL) {
                for (p in budget.chatPercentileNs.keys) chat[p] = percentile(p)
            }
            step to Timing(sorted.size, percentile(95), sorted.last(), sorted.count { it > budget.frameNs })
        }
        val missed = chat.filter { (p, ns) -> ns > budget.chatPercentileNs.getValue(p) }.keys
        val peak = steps.maxOf { it.peakImageBytes }
        val sizes = bubbles.minOf { it.encodedBytes }..bubbles.maxOf { it.encodedBytes }
        return Report(delays, sizes, timing, chat, missed, peak, peak < budget.imageBytes, depth)
    }
}
