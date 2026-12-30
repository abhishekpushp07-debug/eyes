package studio.sim

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import java.util.BitSet
import java.util.Locale

/** Evidence must be available during the question. A pin earned later cannot help. */
internal class RouteEvidence(
    private val pack: EpisodePack,
    val random: Boolean,
    val season: SeasonRules.Route? = null,
    val sample: Boolean = false,
    val evening: Evening? = null,
) {
    private val possible = BitSet()
    var diagnosis: Diagnosis? = null
    var checked = ZERO
        private set
    var violations = ZERO
        private set

    fun observe(step: Step) {
        if (sample) {
            checked++
            if (Invariants.check(pack, step.world).isNotEmpty()) violations++
        }
        season?.observe(step.world)
        val choice = step.block as? Block.NeedsChoice
        if (choice != null) visit(choice.interaction, step.world)
        for (index in step.world.pending.optional) visit(index, step.world)
    }

    private fun visit(
        index: Int,
        world: World,
    ) {
        val question = pack.interactions[index]
        if (question.present != Presentation.PROOF || possible[index]) return
        val available =
            question.options.any { answer ->
                answer.result == ChoiceResult.RIGHT &&
                    answer.pins.any { it in world.inventory.pins || it in world.pending.offers }
            }
        if (available) possible.set(index)
    }

    fun couldWin(index: Int): Boolean = possible[index]
}

internal data class WriterNotes(
    val choices: List<String>,
    val proofs: List<String>,
    val flags: List<String>,
    val rules: List<String>,
    val season: List<String>,
)

/** Only the campaign's ordered consumer updates counters. Each player has one first pick per question. */
internal class WriterMetrics(
    private val episode: LoweredEpisode,
) {
    private val pack = episode.pack
    private val asks = pack.ops.indices.filter { pack.ops[it] is Op.Ask }
    private val reached = IntArray(pack.interactions.size)
    private val random = IntArray(pack.interactions.size)
    private val missed = IntArray(pack.interactions.size)
    private val first = pack.interactions.map { IntArray(it.options.size) }

    fun record(trace: RunTrace<World, Input>) {
        val evidence = trace.evidence ?: return
        for (pc in asks) {
            if (!trace.ops[pc]) continue
            val index = (pack.ops[pc] as Op.Ask).interaction
            reached[index]++
            if (evidence.random) random[index]++
            if (!evidence.couldWin(index)) missed[index]++
        }
        if (!evidence.random) return
        val counted = BitSet()
        for ((index, option) in trace.picks.keys) {
            if (!counted[index]) first[index][option]++
            counted.set(index)
        }
    }

    fun notes(
        coverage: EpisodeCoverage,
        rules: List<String>,
        season: List<String> = emptyList(),
    ): WriterNotes {
        val choices = mutableListOf<String>()
        val proofs = mutableListOf<String>()
        for (pc in asks) {
            val index = (pack.ops[pc] as Op.Ask).interaction
            val question = pack.interactions[index]
            val source = episode.sources.refs[pc].position()
            if (question.present == Presentation.PROOF && missed[index] > reached[index] / TWO) {
                proofs.add("$source · ${missed[index]} of ${reached[index]} routes")
            }
            if (question.options.size < TWO) continue
            first[index].forEachIndexed { option, count ->
                if (dominates(count, random[index])) {
                    choices.add("$source · option ${option.inc()} first for $count of ${random[index]} players")
                }
            }
        }
        return WriterNotes(choices, proofs, unset(coverage.flags.keys), rules, season)
    }

    private fun unset(seen: Set<FlagId>): List<String> {
        val references = linkedMapOf<FlagId, SourceRef>()
        for ((pc, op) in pack.ops.withIndex()) {
            val flags =
                when (op) {
                    is Op.Ask -> pack.interactions[op.interaction].options.flatMap { it.flags }
                    is Op.JumpUnless -> op.expr.flags
                    else -> emptyList()
                }
            for (flag in flags) if (flag !in seen) references.putIfAbsent(flag, episode.sources.refs[pc])
        }
        return references.map { (flag, source) -> "${flag.value} at ${source.position()}" }
    }
}

internal fun dominates(
    count: Int,
    total: Int,
): Boolean = count * FIVE > total * FOUR

private fun EndingRule.kind(episode: Int): String? =
    when (this) {
        is EndingRule.AlwaysBy -> if (episode == at) "always by" else null
        is EndingRule.ExactlyOneOf -> if (episode == at) "exactly one" else null
        is EndingRule.NeverTogether -> "never together"
    }

internal fun ruleResults(
    episode: Int,
    rules: List<EndingRule>,
    failures: List<RuleFailure>,
    stops: Map<Stop, Int>,
): List<String> =
    rules.mapIndexedNotNull { index, rule ->
        val kind = rule.kind(episode) ?: return@mapIndexedNotNull null
        val errors = failures.filter { it.episode == episode && it.ruleIndex == index }
        val status =
            when {
                errors.isNotEmpty() -> "failures ${errors.size}, first seed ${errors.first().seed}"
                stops[Stop.ENDED] == null -> "no completed runs"
                else -> "passed for ${stops[Stop.ENDED]} endings"
            }
        "Rule ${index.inc()} ($kind) $status"
    }

internal object SimReport {
    fun markdown(
        result: PlaytestResult,
        request: SimRequest,
        selected: List<Int>,
    ): String =
        buildString {
            appendLine("# Campaign")
            appendLine()
            appendLine("Seed ${request.seed} · ${request.runs} planned runs · 200 words per minute")
            appendLine(
                "Invariant violations ${result.failures.invariants} · Failed simulation rules ${result.failures.rules}",
            )
            appendLine(
                "Invariants checked at every step in 1 of every $INVARIANT_INTERVAL runs " +
                    "(${result.report.sampledSteps} states) and at the end of all other episodes.",
            )
            failures(result.report)
            for (index in selected) {
                appendLine()
                appendLine("## Episode ${index.inc()}")
                appendLine()
                appendLine(stops(result.report.stops[index]))
                val episode = result.episodes[index]
                appendLine(reading(episode.words))
                val coverage = episode.coverage
                val sides = coverage.branches.values.sumOf { it.size }
                val options = coverage.options.values.count { it > ZERO }
                appendLine(
                    "- **Coverage** ${coverage.executed}/${coverage.total} instructions, " +
                        "$sides/${coverage.branches.size * TWO} branch sides, $options/${coverage.options.size} options",
                )
                appendLine("- **Distinct outcomes carried forward** ${episode.carries.distinct}")
                episode.audience.suspects?.let { appendLine("- **Whom they suspect** $it") }
                val notes = episode.notes
                section("First choices above 80% among random players", notes.choices)
                section("Proofs most routes could not win", notes.proofs)
                section("Lines never reached", result.content[index].summary())
                val unknown = result.guesses(index)
                if (unknown.isNotEmpty()) section("Questions that came before their proof", unknown)
                timeouts(coverage.reached.timeouts)
                section("Flags never set", notes.flags)
                section("Ending rules", notes.rules)
                if (notes.season.isNotEmpty()) section("Season rules", notes.season)
            }
        }

    private fun StringBuilder.failures(report: CampaignReport<Input>) {
        appendLine("Lost opportunities ${report.lost}")
        report.failures.firstOrNull()?.let { failure ->
            appendLine("First failure in episode ${failure.episode}, run ${failure.run}, seed ${failure.seed}")
            failure.diagnosis?.location?.let {
                appendLine(
                    "${failure.stop} at instruction ${it.op}, ${it.source.position()}",
                )
            }
        }
    }

    private fun stops(stops: Map<Stop, Int>): String {
        fun count(reason: Stop) = stops[reason] ?: ZERO
        return "- **${stops.values.sum()} runs** ${count(Stop.ENDED)} ended, ${count(Stop.FAULTED)} faults, " +
            "${count(Stop.SOFT_LOCK)} soft locks, ${count(Stop.BUDGET)} hit the input limit"
    }

    private fun reading(words: ReadingRange?): String {
        if (words == null) return "- **Reading time** No completed runs"
        return "- **Reading time** Shortest ${minutes(
            words.minimumMinutes,
        )}, typical ${minutes(words.medianMinutes)}, " +
            "longest ${minutes(words.maximumMinutes)} minutes (${words.minimum} to ${words.maximum} words)"
    }

    private fun minutes(value: Double) = "%.2f".format(Locale.ROOT, value)

    private fun StringBuilder.timeouts(taken: Map<SourceRef, Int>) {
        if (taken.isEmpty()) return
        section("Time that never ran out", taken.filterValues { it == ZERO }.keys.map { it.position() })
    }

    private fun StringBuilder.section(
        label: String,
        values: List<String>,
    ) {
        val items = if (values.isEmpty()) "None" else values.joinToString(" · ")
        appendLine("- **$label** $items")
    }
}

private fun SourceRef.position(): String = "${file.substringAfterLast('/')} line $line"

internal fun LineSpan.position(): String {
    val name = file.substringAfterLast('/')
    return if (lines.first == lines.last) "$name line ${lines.first}" else "$name lines ${lines.first}–${lines.last}"
}

private const val ZERO = 0
private const val TWO = 2
private const val FOUR = 4L
private const val FIVE = 5L
