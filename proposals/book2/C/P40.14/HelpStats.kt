package studio.engine.query

/** One episode, on the engine writer only. No world dependency or player selector. */
internal class HelpStats {
    val episode: Int
    private val run: Run?

    constructor(episode: Int, run: Run? = null) {
        require(episode > 0)
        this.episode = episode
        this.run = run
        run?.attach(this)
    }

    /** The host retains one identity per installed player, title revision and episode run. */
    class Run {
        private var writer: HelpStats? = null

        fun attach(first: HelpStats) {
            require(first.run === this && writer == null) { "A run can have only one initial writer" }
            writer = first
        }

        /** Recover a lost transfer reply without minting a second writer or replaying any step. */
        fun pending(episode: Int, visit: Visit): HelpStats? =
            writer?.takeIf { it.episode == episode && it.active == visit }

        fun replace(old: HelpStats, visit: Visit): HelpStats? {
            if (writer !== old || old.active != visit) return null
            return HelpStats(old).also { writer = it }
        }
    }

    enum class Kind { Written, Kind, Place, Options }
    data class Visit(val interaction: Int, val occurrence: Long)
    data class Question(
        val misses: Int, val steps: List<Kind>, val optionsUsed: Boolean, val coachShown: Boolean, val elapsedMs: Long
    )
    data class Totals(
        val misses: Long, val steps: Map<Kind, Int>, val options: Int, val coaches: Int, val elapsedMs: Long
    )

    private val completed = linkedMapOf<Visit, Question>()
    private var retired = false
    private var active: Visit? = null
    private var start = 0L
    private var lastEvent = 0L
    private val steps = mutableListOf<Kind>()

    fun open(visit: Visit, directorMs: Long): Boolean {
        if (retired || active != null || visit in completed || directorMs < lastEvent) return false
        if (visit.interaction < 0 || visit.occurrence < 0) return false
        active = visit
        start = directorMs
        lastEvent = directorMs
        steps.clear()
        return true
    }

    /** The writer checks current eligibility and the authored step. Only written hints may repeat. */
    fun accept(visit: Visit, ordinal: Int, kind: Kind, directorMs: Long = lastEvent): Boolean {
        if (visit != active || ordinal != steps.size || directorMs < lastEvent) return false
        val previous = steps.lastOrNull()
        val allowed = when (kind) {
            Kind.Written, Kind.Kind -> previous == null || previous == Kind.Written
            Kind.Place -> previous == Kind.Kind
            Kind.Options -> previous != Kind.Options
        }
        if (!allowed) return false
        steps.add(kind)
        lastEvent = directorMs
        return true
    }

    /** Reconcile a lost acknowledgement on the writer. List indices are the committed ordinals. */
    fun committed(run: Run, visit: Visit): List<Kind>? =
        if (run === this.run && visit == active) java.util.Collections.unmodifiableList(steps.toList()) else null

    /** Transfer one pending visit and its history on the serialized writer, then invalidate stale callbacks. */
    fun replace(run: Run, visit: Visit): HelpStats? = run.replace(this, visit)

    private constructor(old: HelpStats) {
        episode = old.episode
        run = old.run
        completed.putAll(old.completed)
        active = old.active
        start = old.start
        lastEvent = old.lastEvent
        steps.addAll(old.steps)
        old.retired = true
        old.active = null
        old.completed.clear()
        old.steps.clear()
    }

    fun answer(visit: Visit, directorMs: Long, misses: Int, optionsUsed: Boolean, coachShown: Boolean): Boolean {
        if (visit != active || directorMs < lastEvent || misses < 0) return false
        completed[visit] = Question(misses, steps.toList(), optionsUsed, coachShown, directorMs - start)
        lastEvent = directorMs
        active = null
        return true
    }

    /** A lost answer reply can be checked even while a later visit is open. This never claims a skill write. */
    fun answered(run: Run, visit: Visit): Question? {
        if (run !== this.run || retired) return null
        val row = completed[visit] ?: return null
        return row.copy(steps = java.util.Collections.unmodifiableList(row.steps))
    }

    fun questions(): Map<Visit, Question> = completed.mapValues { (_, q) -> q.copy(steps = q.steps.toList()) }

    /** A developer replay must match every answered visit in order before joining the completed episode. */
    fun matches(expectedEpisode: Int, order: List<Visit>): Boolean = matches(expectedEpisode, order, null)

    fun matches(expectedEpisode: Int, order: List<Visit>, expectedRun: Run?): Boolean {
        if (expectedRun !== run || expectedEpisode != episode || retired || active != null) return false
        // Reading a borrowed replay list can synchronously open another visit or replace the writer.
        val replay = order.toList()
        return !retired && active == null && completed.keys.toList() == replay
    }

    fun totals(): Totals {
        val rows = completed.values
        return Totals(
            rows.sumOf { it.misses.toLong() },
            rows.asSequence().flatMap { it.steps }.groupingBy { it }.eachCount(),
            rows.count { it.optionsUsed },
            rows.count { it.coachShown },
            rows.fold(0L) { sum, q -> Math.addExact(sum, q.elapsedMs) }
        )
    }
}
