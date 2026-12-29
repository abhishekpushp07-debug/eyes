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
        val ladder: List<Step>
    )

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
    ): List<Step> {
        fun current() = check(isCurrent()) { "Replaced occurrence at ${q.site}" }
        fun apply(move: Move) {
            check(send(move)) { "Rejected $move at ${q.site}" }
            if (move !is Move.Choose) current()
        }
        current()
        val steps = q.ladder.toList()
        if (q.form != null) {
            require(q.missLimit >= 0 && q.waitMs > 0)
            val tail = steps.dropWhile { it == Step.Written }
            check(tail == listOf(Step.Kind, Step.Place, Step.Options) || tail == listOf(Step.Kind, Step.Options) ||
                tail == listOf(Step.Options)) { "Invalid or unavailable ladder at ${q.site}" }
            check(q.candidates.distinctBy { it.id }.size == q.candidates.size) { "Ambiguous candidate at ${q.site}" }
            val wrong = q.candidates.filter { it.form == q.form && !it.acceptable }
            repeat(q.missLimit) { apply(Move.Miss(choose(q.site, wrong).id)) }
            apply(Move.Wait(q.waitMs))
            steps.forEachIndexed { ordinal, step -> apply(Move.Hint(ordinal, step)) }
        }
        val offered = options()
        current()
        check(offered.distinctBy { it.id }.size == offered.size) { "Ambiguous option at ${q.site}" }
        val eligible = if (q.form == null) offered else offered.filter { it.acceptable }
        apply(Move.Choose(choose(q.site, eligible).id))
        return if (q.form == null) emptyList() else steps
    }
}

/** Aggregate successful visits on the campaign observer. Repeated written hints retain distinct ordinals. */
internal class BeginnerCounts {
    data class Taken(val ordinal: Int, val step: BeginnerPolicy.Step)
    private val counts = mutableMapOf<BeginnerPolicy.Site, MutableMap<Taken, Int>>()

    fun record(site: BeginnerPolicy.Site, steps: List<BeginnerPolicy.Step>) {
        val row = counts.getOrPut(site) { mutableMapOf() }
        steps.forEachIndexed { ordinal, step -> row.merge(Taken(ordinal, step), 1, Int::plus) }
    }

    fun steps(site: BeginnerPolicy.Site) = counts.getValue(site).toMap()

    fun topTwenty(): List<Pair<BeginnerPolicy.Site, Int>> = counts.map { (site, row) ->
        site to row.filterKeys { it.step == BeginnerPolicy.Step.Options }.values.sum()
    }.filter { it.second > 0 }.sortedWith(
        compareByDescending<Pair<BeginnerPolicy.Site, Int>> { it.second }
            .thenBy { it.first.episode }.thenBy { it.first.interaction }
    ).take(20)
}
