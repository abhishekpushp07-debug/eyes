package studio.sim.policy

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.sim.Bot
import studio.sim.CampaignReport
import studio.sim.ExecutionCounts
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

/** The VM reads choice directions by the first Ask's op index. Timeout inputs carry interaction indices. */
private fun EpisodePack.deadlines(): Map<Expiry.Deadline, Int> = buildMap {
    if (direction.isEmpty()) return@buildMap
    val seen = mutableSetOf<Int>()
    for ((pc, op) in ops.withIndex()) {
        if (op !is Op.Ask) continue
        val first = seen.add(op.interaction)
        val fields = direction["choice.$pc"] ?: continue
        if ("deadline" !in fields && "onTimeout" !in fields) continue
        require(first) { "Deadline on repeated Ask at op $pc" }
        val seconds = (fields["deadline"] as? JsonPrimitive)?.intOrNull
        require(seconds != null && seconds > 0) { "Invalid deadline at op $pc" }
        val option = fields["onTimeout"]?.let { requireNotNull((it as? JsonPrimitive)?.intOrNull) }
        put(Expiry.Deadline(op.interaction, option), seconds)
    }
}

/** Only a staged transition whose publication was refused may be retried. */
internal sealed interface Publication {
    data class Committed(val step: Step) : Publication
    data object Refused : Publication
    data object Fault : Publication
}

/** A replayed Step can look identical even when its pending timeout now resolves differently. */
internal data class RetryBindings(
    val contentHash: String,
    val compiled: Map<Expiry.Deadline, Int>,
    val domain: Set<Expiry.Deadline>,
)

internal class StoredRun(
    val trace: RunTrace<World, Input>,
    val refused: Step?,
    val budget: Int,
    val episodeSeed: Rng,
    val bindings: RetryBindings,
)

/** A host can supply independent bindings for a custom Step transition. */
internal class VmDeadlines(private val pack: EpisodePack, sites: Collection<Expiry.Deadline>? = null) {
    private val compiled = pack.deadlines()
    val domain = sites?.toSet() ?: compiled.keys
    private val bindings = RetryBindings(pack.header.contentHash, compiled, domain)
    private val byIndex = domain.associateBy { it.interaction }

    init {
        require(byIndex.size == (sites?.size ?: compiled.size))
        for (site in domain) {
            val question = requireNotNull(pack.interactions.getOrNull(site.interaction))
            require(site.option == null || site.option in question.options.indices)
        }
    }

    fun expiry(input: Input): Expiry.Deadline? =
        if (input is Input.Timeout) requireNotNull(byIndex[input.interaction]) else null

    private fun requireCompiled() {
        require(domain == compiled.keys) { "Deadline coverage differs from the pack" }
    }

    /** Seed a new wait from the same direction as coverage. Restores use the saved remainder. */
    fun boundSeconds(interaction: Int): Int {
        requireCompiled()
        return compiled.getValue(requireNotNull(byIndex[interaction]))
    }

    enum class AskReach { NO_PATH, UNVISITED, VISITED }

    /** Classify misses from episode entry. A visited Ask alone cannot prove a timer was offered. */
    fun missedAsks(episode: WaitCampaign.Episode, campaign: CampaignReport<Input>): Map<Int, AskReach> {
        requireCompiled()
        require(episode.hits.keys.filterIsInstance<Expiry.Deadline>().toSet() == domain)
        val visited = campaign.ops[episode.episode - 1]
        val misses = episode.missedDeadlines.associateWith { AskReach.NO_PATH }.toMutableMap()
        if (misses.isEmpty()) return misses
        // The VM permits only forward jumps. Follow both conditional edges without guessing flags.
        val possible = BooleanArray(pack.ops.size + 1)
        possible[0] = true
        for ((pc, op) in pack.ops.withIndex()) {
            if (op is Op.Ask && op.interaction in misses) {
                // Any repeated Ask can open the interaction even if the first binding was bypassed.
                if (visited[pc]) misses[op.interaction] = AskReach.VISITED
                else if (possible[pc] && misses[op.interaction] == AskReach.NO_PATH) {
                    misses[op.interaction] = AskReach.UNVISITED
                }
            }
            if (!possible[pc]) continue
            when (op) {
                is Op.Jump -> if (op.to in pc + 1 until pack.ops.size) possible[op.to] = true
                is Op.JumpUnless -> if (op.to in pc + 1 until pack.ops.size) {
                    possible[op.to] = true
                    possible[pc + 1] = true
                }
                is Op.Lock -> if (!op.endsEpisode) possible[pc + 1] = true
                else -> possible[pc + 1] = true
            }
        }
        return misses
    }

    /** Run a compiled pack in virtual time. Coverage must match the option the VM actually commits. */
    fun play(
        start: World,
        policy: Policy<Input>,
        rng: Rng,
        timer: (Step) -> Pair<Int, Long>?,
        vocab: Vocab? = null,
        budget: Int = Bot.DEFAULT_BUDGET,
    ): RunTrace<World, Input> {
        requireCompiled()
        return play(Vm.run(pack, start), policy, rng, timer, vocab, budget, Vm::apply)
    }

    /** Start at Vm.run. The host supplies the earliest running (interaction, remainingMs) and Vm::apply. */
    fun play(
        initial: Step,
        policy: Policy<Input>,
        rng: Rng,
        timer: (Step) -> Pair<Int, Long>?,
        vocab: Vocab? = null,
        budget: Int = Bot.DEFAULT_BUDGET,
        advance: (EpisodePack, World, Input) -> Outcome<Step>,
    ): RunTrace<World, Input> =
        playStored(initial, policy, rng, timer, vocab, budget) { episode, world, input ->
            advance(episode, world, input).getOrNull()?.let { Publication.Committed(it) } ?: Publication.Fault
        }.trace

    fun playStored(
        initial: Step,
        policy: Policy<Input>,
        rng: Rng,
        timer: (Step) -> Pair<Int, Long>?,
        vocab: Vocab? = null,
        budget: Int = Bot.DEFAULT_BUDGET,
        claimNext: (() -> Boolean)? = null,
        advance: (EpisodePack, World, Input) -> Publication,
    ): StoredRun {
        var refused: Step? = null
        var committed = 0
        val bot = Bot<Step, Input>(
            terminal = { step ->
                when {
                    step.block == Block.Ended && step.world.status == Status.ENDED -> Stop.ENDED
                    step.block == Block.Ended || step.block == Block.Faulted -> Stop.FAULTED
                    step.world.status != Status.RUNNING -> Stop.FAULTED
                    // Bot tests the terminal state before its budget. Never claim a move it cannot offer.
                    committed in 1 until budget && claimNext?.invoke() == false -> Stop.FAULTED
                    else -> null
                }
            },
            valid = { step, seed ->
                val active = timer(step)
                if (active == null) VmMoves.valid(pack, step, seed, vocab)
                else valid(step, seed, active.first, active.second, vocab)
            },
            apply = { step, input, ops ->
                when (val result = advance(pack, step.world, input)) {
                    is Publication.Committed -> result.step.takeUnless { it.world == step.world }
                        ?.also {
                            committed++
                            it.visited.forEach(ops::set)
                        }
                    Publication.Refused -> {
                        refused = step
                        null
                    }
                    Publication.Fault -> null
                }
            },
        )
        val run = bot.play(initial, policy, rng, budget)
        initial.visited.forEach(run.ops::set)
        val execution = ExecutionCounts(run.ops, run.picks, run.counts)
        return StoredRun(RunTrace(run.journal, run.world.world, execution, run.stop), refused, budget, rng, bindings)
    }

    /** Replay only committed inputs in memory. The host reapplies the recorded story clock before each timeout. */
    fun rebuild(
        start: World,
        committed: List<Input>,
        stillCurrent: () -> Boolean,
        atTimeout: (World, Input.Timeout) -> World,
    ): Step {
        requireCompiled()
        var step = Vm.run(pack, start)
        for (input in committed) {
            val world = if (input is Input.Timeout) atTimeout(step.world, input) else step.world
            step = requireNotNull(Vm.apply(pack, world, input).getOrNull()) { "Invalid committed input" }
        }
        require(stillCurrent()) { "Saved visit changed during replay" }
        return step
    }

    /** Claim the replayed checkpoint, then each newly published checkpoint, before offering its move. */
    fun resume(
        initial: Step,
        committed: List<Input>,
        previous: StoredRun,
        policy: Policy<Input>,
        rng: Rng,
        timer: (Step) -> Pair<Int, Long>?,
        claim: () -> Boolean,
        vocab: Vocab? = null,
        budget: Int = previous.budget,
        advance: (EpisodePack, World, Input) -> Publication,
    ): StoredRun {
        require(rng == previous.episodeSeed) { "Retry needs the original episode seed" }
        require(bindings == previous.bindings) { "Retry needs the original pack hash and deadline bindings" }
        require(initial == previous.refused) { "No matching refused publication" }
        val failed = previous.trace
        val prefix = failed.journal
        require(failed.stop == Stop.FAULTED && initial.world.status == Status.RUNNING)
        require(initial.world == failed.world && committed == prefix && initial.visited.all(failed.ops::get))
        require(budget in prefix.size..previous.budget)
        if (budget > prefix.size) require(claim()) { "Saved visit changed before the offer" }
        // Bot consumes one draw per move. Reuse the refused move's draw and prior policy history.
        var cursor = rng
        repeat(prefix.size) { cursor = cursor.nextLong().second }
        val continued = Policy<Input> { moves, history, draw -> policy.choose(moves, prefix + history, draw) }
        val retry = playStored(initial, continued, cursor, timer, vocab, budget - prefix.size, claim, advance)
        val tail = retry.trace
        fun <K> sum(first: Map<K, Int>, second: Map<K, Int>) = first.toMutableMap().apply {
            second.forEach { (key, count) -> merge(key, count, Int::plus) }
        }
        tail.ops.or(failed.ops)
        val execution = ExecutionCounts(tail.ops, sum(failed.picks, tail.picks), sum(failed.counts, tail.counts))
        val trace = RunTrace(prefix + tail.journal, tail.world, execution, tail.stop)
        return StoredRun(trace, retry.refused, budget, rng, bindings)
    }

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
        check(campaign.failures.isEmpty()) {
            val first = campaign.failures.first()
            "Unfinished runs=${campaign.failures.size}, first ${first.stop} in episode ${first.episode}, " +
                "run ${first.run}, seed ${first.seed}"
        }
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
