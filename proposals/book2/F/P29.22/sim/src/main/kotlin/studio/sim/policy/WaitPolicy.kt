package studio.sim.policy

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import studio.sim.CampaignReport
import studio.sim.FirstRight
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey
import studio.sim.Policy
import studio.sim.RunTrace
import studio.sim.Stop
import studio.sim.VmMoves

/** One episode's bound outcomes. Null means a timed skip. Zero selects the first option. */
internal sealed interface Expiry {
    data class Deadline(val interaction: Int, val option: Int?) : Expiry {
        init {
            require(interaction >= 0 && (option == null || option >= 0))
        }
    }

    data class Fallback(val event: Int) : Expiry {
        init {
            require(event >= 0)
        }
    }
}

/** One pack's validated deadline bindings, including questions that no run visits. */
internal class VmDeadlines(private val pack: EpisodePack, sites: Collection<Expiry.Deadline>) {
    private val byIndex = sites.associateBy { it.interaction }

    init {
        require(byIndex.size == sites.size)
        for (site in sites) {
            val question = requireNotNull(pack.interactions.getOrNull(site.interaction))
            require(site.option == null || site.option in question.options.indices)
        }
    }

    fun expiry(input: Input): Expiry.Deadline? =
        if (input is Input.Timeout) requireNotNull(byIndex[input.interaction]) else null

    /** The director supplies the earliest running timer. Never resurrect a closed prompt at zero. */
    fun valid(
        step: Step,
        rng: Rng,
        interaction: Int,
        remainingMs: Long,
        vocab: Vocab? = null,
    ): List<Move<Input>> {
        val pending = step.world.pending
        require(step.world.status == Status.RUNNING && step.block != Block.Ended && step.block != Block.Faulted)
        val blocking = (step.block as? Block.NeedsChoice)?.interaction
        require(interaction in pending.optional || (interaction == pending.interaction && interaction == blocking))
        return VmMoves.valid(pack, step, rng, vocab).withExpiry(Input.Timeout(interaction), remainingMs, ::expiry)
    }
}

/** Add the host's earliest active expiry to the ordinary Moves.valid() result. Zero is already due. */
internal fun <I : Any> List<Move<I>>.withExpiry(
    input: I,
    remainingMs: Long,
    expiry: (I) -> Expiry?,
): List<Move<I>> {
    require(remainingMs >= 0)
    require(none { expiry(it.input) != null }) { "Offer only the earliest active expiry" }
    val due = when (val site = requireNotNull(expiry(input))) {
        is Expiry.Deadline -> Move(input, MoveKind.CHOOSE, site.option?.let { OptionKey(site.interaction, it) })
        is Expiry.Fallback -> Move(input, MoveKind.TARGET)
    }
    return if (remainingMs == 0L || isEmpty()) listOf(due) else listOf(due) + this
}

/** Choose whether to wait when a player gesture is still possible. */
internal class WaitPolicy<I : Any>(
    private val percent: Int,
    private val ordinary: Policy<I> = FirstRight(),
    private val expiry: (I) -> Expiry?,
) : Policy<I> {
    init {
        require(percent in 0..100)
    }

    override fun choose(moves: List<Move<I>>, history: List<I>, rng: Rng): Move<I> {
        val due = moves.firstOrNull { expiry(it.input) != null } ?: return ordinary.choose(moves, history, rng)
        val actions = moves.filter { expiry(it.input) == null }
        require(actions.size == moves.size - 1) { "Offer only the earliest active expiry" }
        if (actions.isEmpty() || rng.fork("wait").nextInt(100).first < percent) return due
        return ordinary.choose(actions, history, rng)
    }
}

/** Supply the full bound domain once per episode, including sites no run visits. */
internal class WaitCoverage<I : Any>(domain: Set<Expiry>, private val expiry: (I) -> Expiry?) {
    private val counts = domain.associateWith { 0 }.toMutableMap()
    private var failures = 0

    fun record(trace: RunTrace<*, I>) {
        if (trace.stop != Stop.ENDED) failures++
        for (input in trace.journal) {
            val hit = expiry(input) ?: continue
            counts[hit] = counts.getValue(hit) + 1
        }
    }

    fun report(): Map<Expiry, Int> {
        check(failures == 0) { "$failures unfinished runs" }
        return counts.toMap()
    }

    fun missedDeadlines(): List<Int> =
        report().mapNotNull { (site, count) ->
            if (site is Expiry.Deadline && count == 0) site.interaction else null
        }.sorted()
}

/** Campaign.observe publishes in run order, with one-based episode numbers and episode-local ids. */
internal class WaitCampaign<I : Any>(domains: List<Set<Expiry>>, expiry: (Int, I) -> Expiry?) {
    constructor(domains: List<Set<Expiry>>, expiry: (I) -> Expiry?) : this(domains, { _, input -> expiry(input) })

    private val episodes = domains.mapIndexed { index, domain ->
        WaitCoverage<I>(domain) { input -> expiry(index + 1, input) }
    }
    private val seen = IntArray(domains.size)
    private var contiguous = true

    data class Episode(val episode: Int, val hits: Map<Expiry, Int>, val missedDeadlines: List<Int>)

    fun observe(run: Int, episode: Int, trace: RunTrace<*, I>) {
        require(episode in 1..episodes.size)
        val index = episode - 1
        // An earlier episode can fail and skip later observations. Let Campaign retain that failure.
        if (run != seen[index]) contiguous = false
        episodes[index].record(trace)
        seen[index]++
    }

    fun report(campaign: CampaignReport<I>): List<Episode> {
        check(campaign.failures.isEmpty()) { "${campaign.failures.size} unfinished runs" }
        check(contiguous) { "Missing or duplicated campaign observation" }
        check(episodes.isNotEmpty() && campaign.stops.size == episodes.size)
        val runs = seen.first()
        check(runs > 0)
        val expected = mapOf(Stop.ENDED to runs)
        return episodes.mapIndexed { index, coverage ->
            check(seen[index] == runs && campaign.stops[index] == expected) {
                "Incomplete coverage for episode ${index + 1}"
            }
            Episode(index + 1, coverage.report(), coverage.missedDeadlines())
        }
    }
}
