package studio.benchmark

/** Reduce two captures of the same fully voiced route on one device, outside the measured path. */
internal object AudioBenchmark {
    data class Line(
        val ordinal: Int,
        val warm: Boolean,
        val revealNs: Long,
        val firstAudibleNs: Long,
        val cutEndNs: Long? = null
    )

    data class Day(
        val lines: List<Line>,
        val underrunsBefore: Long,
        val underrunsAfter: Long,
        val loadedCueBytes: Long
    )

    /** Frozen and resumed positions use the same day timeline, independent of the capture clock. */
    data class Pause(
        val offNs: Long,
        val onNs: Long,
        val playingBeforeResume: Int,
        val frozenTick: Long,
        val resumedVoiceTick: Long,
        val resumedCaptionTick: Long
    )

    data class Timing(val latencyNs: Long, val warm: Boolean, val cutGapNs: Long?) {
        val warmLate = warm && latencyNs > 80_000_000L
    }

    data class Metrics(val timings: List<Timing>, val underruns: Long, val loadedCueBytes: Long)

    data class Report(val ordinary: Metrics, val interrupted: Metrics, val pause: Pause) {
        val screenOffNs = pause.onNs - pause.offNs
        val quietBeforeResume = pause.playingBeforeResume == 0
        val inStep = pause.resumedVoiceTick == pause.frozenTick && pause.resumedCaptionTick == pause.frozenTick
    }

    fun reduce(ordinary: Day, interrupted: Day, pause: Pause): Report {
        val lines = interrupted.lines
        require(lines.isNotEmpty() && lines.size == ordinary.lines.size)
        require(pause.offNs in 0..pause.onNs && pause.onNs - pause.offNs >= 10_000_000_000L)
        require(lines.first().firstAudibleNs < pause.offNs && lines.last().revealNs >= pause.onNs)
        require(pause.playingBeforeResume >= 0 && pause.frozenTick >= 0)
        require(pause.resumedVoiceTick >= 0 && pause.resumedCaptionTick >= 0)
        fun measure(day: Day, sleep: Pause? = null): Metrics {
            // Both endpoints must lie on the same side of sleep, even for a negative cut gap.
            fun elapsed(start: Long, end: Long): Long {
                if (sleep != null) require(maxOf(start, end) < sleep.offNs || minOf(start, end) >= sleep.onNs)
                return end - start
            }
            require(day.underrunsBefore in 0..day.underrunsAfter && day.loadedCueBytes >= 0)
            val timings = day.lines.mapIndexed { index, line ->
                require(line.ordinal == index && line.revealNs in 0..line.firstAudibleNs)
                if (index > 0) {
                    val previous = day.lines[index - 1]
                    require(line.revealNs >= previous.revealNs && line.firstAudibleNs > previous.firstAudibleNs)
                }
                val gap = line.cutEndNs?.let { end ->
                    require(end >= line.firstAudibleNs && index < day.lines.lastIndex)
                    elapsed(end, day.lines[index + 1].firstAudibleNs)
                }
                Timing(elapsed(line.revealNs, line.firstAudibleNs), line.warm, gap)
            }
            require(timings.any { it.warm } && timings.any { it.cutGapNs != null })
            return Metrics(timings, day.underrunsAfter - day.underrunsBefore, day.loadedCueBytes)
        }

        return Report(measure(ordinary), measure(interrupted, pause), pause)
    }
}
