package studio.script.compiler.report

/** Normal-speed observations from one pinned episode. All times are virtual milliseconds. */
public object PaceReport {
    public enum class Kind { ARRIVAL, BURST_ARRIVAL, READ, CHOICE, WAIT, TENSION, SILENCE, CLOCK }

    public data class Event(
        public val atMs: Long,
        public val line: Int,
        public val kind: Kind,
        public val durationMs: Long = 0,
    )

    public data class Route(public val elapsedMs: Long, public val events: List<Event>)

    public data class Reading(public val firstLine: Int, public val lastLine: Int, public val durationMs: Long)

    public data class Summary(
        public val elapsedMs: Long,
        public val reading: Reading?,
        public val longestWait: Event?,
        public val arrivalsByMinute: List<Int>,
        public val marks: List<Event>,
        public val strip: String,
    )

    /** Choose actual routes. Keep campaign order for ties and use the upper middle for even counts. */
    public fun select(routes: List<Route>): List<Summary> {
        require(routes.isNotEmpty())
        for (route in routes) {
            // Bound the printable output before allocating columns, even for malformed external traces.
            require(route.elapsedMs in 0L..30_000L * 100_000)
            var previous = 0L
            for (event in route.events) {
                require(event.line > 0 && event.atMs in previous..route.elapsedMs)
                require(event.durationMs in 0L..(route.elapsedMs - event.atMs))
                if (event.durationMs != 0L) {
                    require(event.kind == Kind.WAIT || event.kind == Kind.CLOCK || event.kind == Kind.SILENCE)
                }
                if (event.kind == Kind.ARRIVAL || event.kind == Kind.BURST_ARRIVAL) require(route.elapsedMs > 0)
                previous = event.atMs
            }
        }
        val ordered = routes.sortedBy { it.elapsedMs }
        return listOf(ordered.first(), ordered[ordered.size / 2], ordered.last()).map(::summarize)
    }

    private fun summarize(route: Route): Summary {
        val bins = IntArray(((route.elapsedMs + 29_999L) / 30_000L).toInt())
        val minutes = IntArray((bins.size + 1) / 2)
        val marks = mutableListOf<Event>()
        var longest: Reading? = null
        var wait: Event? = null
        var start: Event? = null
        var lastLine = 0

        fun finish(atMs: Long) {
            val first = start ?: return
            val duration = atMs - first.atMs
            if (duration > (longest?.durationMs ?: -1L)) longest = Reading(first.line, lastLine, duration)
            start = null
        }

        for (event in route.events) {
            when (event.kind) {
                Kind.ARRIVAL, Kind.BURST_ARRIVAL, Kind.READ -> {
                    if (start == null) start = event
                    lastLine = event.line
                    if (event.kind != Kind.READ) {
                        val column = minOf((event.atMs / 30_000L).toInt(), bins.lastIndex)
                        bins[column]++
                        minutes[column / 2]++
                    }
                    if (event.kind == Kind.BURST_ARRIVAL) marks.add(event)
                }
                Kind.CHOICE -> finish(event.atMs)
                Kind.WAIT -> if (event.durationMs > (wait?.durationMs ?: -1L)) wait = event
                Kind.TENSION, Kind.SILENCE, Kind.CLOCK -> marks.add(event)
            }
        }
        finish(route.elapsedMs)
        val strip = buildString {
            for (count in bins) append(if (count > 9) '+' else count.digitToChar())
        }
        return Summary(route.elapsedMs, longest, wait, minutes.toList(), marks, strip)
    }
}
