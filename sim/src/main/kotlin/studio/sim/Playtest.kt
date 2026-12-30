package studio.sim

import studio.engine.query.InHand
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Hash
import studio.kernel.Rng
import studio.script.compiler.check.SeasonRule
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import java.util.BitSet
import java.util.concurrent.ConcurrentHashMap

internal class Playtest(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
    private val rules: List<EndingRule>,
    season: List<SeasonRule> = emptyList(),
) {
    private val expectations = episodes.indices.map { SeasonRules(it.inc(), season) }
    private val refs = title.manifest.seasons.flatMap { it.episodes }
    private val metrics = episodes.map(::EpisodeMetrics)
    private val carries = CarryMatrix().also { matrix -> episodes.forEach { matrix.usage(it.pack) } }
    private val failures = mutableListOf<RuleFailure>()
    private val endings = mutableListOf<Set<FlagId>>()
    private val finalHashes = mutableListOf<String>()
    private var invariantFailures = ZERO
    private var seed = ZERO.toLong()
    private val proofs = ProofInHand(episodes)

    /** The last evening of each season that goes on. What was open then is open on the next one. */
    private val evenings = ConcurrentHashMap<Int, Evening>()
    private val campaign = Campaign(episodes.size, ::observe, ::play)

    /** The season that a report of [PolicyMix.alone] names by its seed. */
    fun replay(seed: Long): List<RunTrace<World, Input>> = campaign.replay(seed, PolicyMix.alone())

    fun run(
        runs: Int,
        rootSeed: Long,
        threads: Int = Runtime.getRuntime().availableProcessors(),
        mix: PolicyMix<Input> = PolicyMix.standard(),
    ): PlaytestResult {
        seed = rootSeed
        val result = campaign.run(runs, rootSeed, mix, threads)
        val rows =
            metrics.mapIndexed { index, item ->
                val number = index.inc()
                val checks = ruleResults(number, rules, failures, result.report.stops[index])
                val season = expectations[index].results(result.report.stops[index])
                val choices = rules.filterIsInstance<EndingRule.ExactlyOneOf>().filter { it.at == number }
                item.finish(carries.summary(number), checks, season, choices)
            }
        val content = DeadContent.scan(episodes, result.report.ops, result.report.stops.map { it.values.sum() })
        val broken = SimulationFailures(invariantFailures, failures.size + expectations.sumOf { it.failures })
        // The campaign delivers traces in seed order. Never certify a partial run set.
        val summary =
            finalHashes.takeIf { it.size == runs }?.let {
                Hash
                    .sha256(
                        it.joinToString("\n").encodeToByteArray(),
                    ).hex
            }
        return PlaytestResult(result.report, rows, broken, content, summary, proofs.asked())
    }

    private fun play(
        run: Int,
        episode: Int,
        previous: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<World, Input> {
        val pack = episodes[episode.dec()].pack
        val carry = previous?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
        val start = World.start(title, pack, carry)
        val last = if (previous == null) null else evenings.remove(run)
        val evening = Evening(episodes[episode.dec()], InHand(title, pack, start, last?.hand), last?.road.orEmpty())
        val evidence =
            RouteEvidence(
                pack,
                policy is Random,
                expectations[episode.dec()].start(start),
                sample = run.inc() % INVARIANT_INTERVAL == ZERO,
                evening = evening,
            )
        val robot = VmRun(pack, title.manifest.vocab, evening = evening, observe = evidence::observe)
        val trace = robot.play(start, WaitPolicy(policy), rng)
        if (trace.stop == Stop.ENDED && episode < episodes.size) evenings[run] = evening
        if (trace.stop != Stop.ENDED) {
            val index = episode.dec()
            evidence.diagnosis = Stuck.diagnose(refs[index].id, episodes[index], start, trace)
        }
        val counts = ExecutionCounts(trace.ops, trace.picks, trace.counts)
        return RunTrace(trace.journal, trace.world, counts, trace.stop, evidence)
    }

    private fun observe(
        run: Int,
        episode: Int,
        trace: RunTrace<World, Input>,
    ) {
        val world = trace.world
        if (episode == FIRST) endings.clear()
        if (episode == episodes.size && trace.stop == Stop.ENDED) finalHashes.add(WorldHash.of(world))
        val index = episode.dec()
        val evidence = checkNotNull(trace.evidence)
        if (evidence.sample) {
            invariantFailures += evidence.violations
        } else if (Invariants.check(episodes[index].pack, world).isNotEmpty()) {
            invariantFailures++
        }
        metrics[index].record(trace)
        evidence.evening?.let { proofs.record(index, it) }
        carries.record(episode, CarryKey(world.flags, world.inventory.pins.keys, world.meters))
        endings.add(world.flags)
        val runSeed = Rng(seed).fork(run.toString()).state
        evidence.season?.let { expectations[index].record(runSeed, it) }
        failures += EndingRules.check(runSeed, endings, rules).filter { it.episode == episode }
    }
}

@Suppress("LongParameterList") // One flat result, and the last one has a default.
internal data class PlaytestResult(
    val report: CampaignReport<Input>,
    val episodes: List<EpisodeMetrics.Result>,
    val failures: SimulationFailures,
    val content: List<ContentFindings>,
    val summaryHash: String?,
    /** For each episode what was in hand at its questions. */
    val proofs: List<List<AskedProof>> = emptyList(),
) {
    fun summary(request: SimRequest): SimSummary {
        val selected =
            report.stops.filterIndexed { index, _ ->
                request.episode == null ||
                    index < request.episode
            }

        fun count(stop: Stop) = selected.sumOf { it[stop] ?: ZERO }
        return SimSummary(
            selected.size,
            request.runs,
            count(Stop.FAULTED),
            count(Stop.SOFT_LOCK) + count(Stop.BUDGET),
            failures,
        )
    }
}

/** Main-line control flow is strictly forward. A missing immediate successor means JumpUnless jumped. */
internal class EpisodeMetrics(
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val coverage = Coverage(episode, emptySet())
    private val lengths = mutableListOf<Int>()
    private val writer = WriterMetrics(episode)
    private val words = RouteWords(episode)
    private val beliefs = Beliefs(pack)
    private val jumps = pack.ops.indices.filter { pack.ops[it] is Op.JumpUnless }

    data class Result(
        val coverage: EpisodeCoverage,
        val words: ReadingRange?,
        val carries: CarrySummary,
        val notes: WriterNotes,
        val audience: Audience,
    )

    /** How many came to each ending of a rule, and whom they suspected that night. */
    data class Audience(
        val endingCounts: List<List<Int>>,
        val suspects: String?,
    )

    fun record(trace: RunTrace<World, Input>) {
        coverage.record(trace.ops, trace.picks, trace.world.flags)
        writer.record(trace)
        beliefs.record(trace.world.result)
        for (pc in jumps) if (trace.ops[pc]) coverage.branch(pc, !trace.ops[pc.inc()])
        for (input in trace.journal) {
            if (input is Input.Present) coverage.shown(input.interaction, input.pin)
            if (input is Input.Timeout) coverage.ranOut(input.interaction)
        }
        if (trace.stop == Stop.ENDED) lengths.add(words.total(trace.ops, trace.picks, trace.world))
    }

    fun finish(
        carries: CarrySummary,
        checks: List<String> = emptyList(),
        season: List<String> = emptyList(),
        choices: List<EndingRule.ExactlyOneOf> = emptyList(),
    ): Result {
        val seen = coverage.report()
        return Result(
            seen,
            lengths.takeIf { it.isNotEmpty() }?.let(PathLength::summarize),
            carries,
            writer.notes(seen, checks, season),
            Audience(choices.map { it.counts(seen.flags) }, beliefs.line()),
        )
    }
}

private class RouteWords(
    episode: LoweredEpisode,
) {
    private val reader = DeliveredWords(episode)
    private val pack = episode.pack
    private val counts =
        pack.ops.mapIndexed { index, op ->
            reader.delivered(index, rendered(op))?.span?.words ?: ZERO
        }
    private val choices =
        buildMap {
            for ((op, ask) in pack.ops.withIndex()) {
                if (ask !is Op.Ask) continue
                val def = pack.interactions[ask.interaction]
                def.options.forEachIndexed { index, option ->
                    val answer = reader.selected(op, index).span.words
                    val outcome =
                        option.outcome.sumOf { item ->
                            val text = rendered(item) ?: ""
                            reader.outcome(op, text).span.words
                        }
                    put(OptionKey(ask.interaction, index), answer + outcome)
                }
            }
        }

    fun total(
        ops: BitSet,
        picks: Map<OptionKey, Int>,
        world: World,
    ): Int {
        val archives = ArchiveVisits(world)
        var sum = ZERO
        var pc = ops.nextSetBit(ZERO)
        while (pc >= ZERO) {
            val enter = pack.ops[pc] as? Op.Enter
            if (enter != null) {
                sum += archives.open(enter.context).sumOf { countWords(it.body.readable()) }
            }
            sum += counts[pc]
            pc = ops.nextSetBit(pc.inc())
        }
        return sum + picks.entries.sumOf { (key, count) -> choices.getValue(key) * count }
    }

    private fun rendered(op: Op): String? =
        when (op) {
            is Op.Say -> {
                op.body.readable()
            }

            is Op.Sys -> {
                op.event.fields.values
                    .joinToString(" ")
            }

            is Op.Narrate -> {
                op.beats.joinToString(" ")
            }

            else -> {
                null
            }
        }
}

internal const val INVARIANT_INTERVAL = 10
private const val ZERO = 0
private const val FIRST = 1
