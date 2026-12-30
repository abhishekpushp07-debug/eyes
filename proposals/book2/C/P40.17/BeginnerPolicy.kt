package studio.sim.policy

import studio.kernel.Rng
import studio.script.model.guidance.Interaction.Form

/** Simulation-only projection. The host supplies the eligible ladder and applies each move to this occurrence. */
internal class BeginnerPolicy(seed: Rng) {
    enum class Step { Written, Kind, Place, Options }
    data class Site(val episode: Int, val interaction: Int)
    data class Candidate(val id: Int, val form: Form, val acceptable: Boolean)
    data class Option(val id: Int, val acceptable: Boolean)
    data class Question(
        val site: Site,
        val form: Form?,
        val candidates: List<Candidate>,
        val missLimit: Int,
        val waitMs: Long,
        val ladder: List<Step>,
        val occurrence: Long = 0
    ) {
        fun snapshot() = copy(
            candidates = java.util.Collections.unmodifiableList(candidates.toList()),
            ladder = java.util.Collections.unmodifiableList(ladder.toList())
        )

        fun valid(): Boolean {
            if (site.episode <= 0 || site.interaction < 0 || occurrence < 0) return false
            if (form == null) return ladder.isEmpty() && missLimit == 0 && waitMs == 0L
            if (missLimit < 0 || waitMs <= 0 || candidates.distinctBy { it.id }.size != candidates.size) return false
            if (missLimit > 0 && candidates.none { it.form == form && !it.acceptable }) return false
            val tail = ladder.dropWhile { it == Step.Written }
            return tail == listOf(Step.Kind, Step.Place, Step.Options) || tail == listOf(Step.Kind, Step.Options) ||
                tail == listOf(Step.Options)
        }
    }

    sealed interface Move {
        data class Miss(val id: Int) : Move
        data class Wait(val ms: Long) : Move
        data class Hint(val ordinal: Int, val step: Step) : Move
        data class Choose(val id: Int) : Move
    }

    private var rng = seed

    private fun <T> choose(site: Site, choices: List<T>): T {
        check(choices.isNotEmpty()) { "No eligible move at $site" }
        val (index, next) = rng.nextInt(choices.size)
        rng = next
        return choices[index]
    }

    /** True means accepted by the writer, including a confirmed answer for Choose. */
    fun answer(
        q: Question,
        send: (Move) -> Boolean,
        isCurrent: () -> Boolean,
        options: () -> List<Option>
    ) {
        fun current() = check(isCurrent()) { "Replaced occurrence at ${q.site}" }
        fun apply(move: Move) {
            check(send(move)) { "Rejected $move at ${q.site}" }
            if (move !is Move.Choose) current()
        }
        current()
        check(q.valid()) { "Invalid question at ${q.site}" }
        val steps = q.ladder.toList()
        if (q.form != null) {
            val wrong = q.candidates.filter { it.form == q.form && !it.acceptable }
            repeat(q.missLimit) { apply(Move.Miss(choose(q.site, wrong).id)) }
            apply(Move.Wait(q.waitMs))
            steps.forEachIndexed { ordinal, step -> apply(Move.Hint(ordinal, step)) }
        }
        val offered = options().toList()
        current()
        check(offered.distinctBy { it.id }.size == offered.size) { "Ambiguous option at ${q.site}" }
        val eligible = if (q.form == null) offered else offered.filter { it.acceptable }
        apply(Move.Choose(choose(q.site, eligible).id))
    }
}

/** Join the completed writer log in occurrence order. Never count a request as a receipt. */
internal class BeginnerCounts {
    data class Receipt(
        val site: BeginnerPolicy.Site, val occurrence: Long, val misses: Int, val elapsedMs: Long,
        val steps: List<BeginnerPolicy.Step>, val optionsUsed: Boolean
    )
    data class Taken(val ordinal: Int, val step: BeginnerPolicy.Step)
    data class Share(val lastSteps: Int, val visits: Int)
    private val recorded = mutableSetOf<Pair<Int, Int>>()
    private val visits = mutableMapOf<BeginnerPolicy.Site, Int>()
    private val counts = mutableMapOf<BeginnerPolicy.Site, MutableMap<Taken, Int>>()

    fun recordEpisode(run: Int, episode: Int, route: List<BeginnerPolicy.Question>, answers: List<Receipt>) {
        require(run >= 0 && episode > 0 && (run to episode) !in recorded)
        // A borrowed list can change between validation and counting, or synchronously deliver another batch.
        val questions = route.map { it.snapshot() }
        val rows = answers.map { it.copy(steps = it.steps.toList()) }
        require(questions.size == rows.size && rows.distinctBy { it.site to it.occurrence }.size == rows.size)
        for ((index, q) in questions.withIndex()) {
            require(q.valid())
            val a = rows[index]
            require(q.site.episode == episode && a.site == q.site && a.occurrence == q.occurrence && a.occurrence >= 0)
            if (q.form == null) {
                require(a.steps.isEmpty() && a.misses == 0 && a.elapsedMs >= 0)
            } else {
                require(a.misses == q.missLimit && a.elapsedMs >= q.waitMs && a.optionsUsed)
                require(a.steps.lastOrNull() == BeginnerPolicy.Step.Options && a.steps == q.ladder)
            }
        }
        require(recorded.add(run to episode))
        for (a in rows) {
            visits.merge(a.site, 1, Int::plus)
            val row = counts.getOrPut(a.site) { mutableMapOf() }
            a.steps.forEachIndexed { ordinal, step -> row.merge(Taken(ordinal, step), 1, Int::plus) }
        }
    }

    fun steps(site: BeginnerPolicy.Site) = counts.getValue(site).toMap()

    fun shares() = counts.mapValues { (site, row) ->
        Share(row.filterKeys { it.step == BeginnerPolicy.Step.Options }.values.sum(), visits.getValue(site))
    }

    fun topTwenty(): List<Pair<BeginnerPolicy.Site, Int>> = shares().map { (site, share) ->
        site to share.lastSteps
    }.filter { it.second > 0 }.sortedWith(
        compareByDescending<Pair<BeginnerPolicy.Site, Int>> { it.second }
            .thenBy { it.first.episode }.thenBy { it.first.interaction }
    ).take(20)
}
