package studio.app.audit.beta

internal enum class Season { SIGHTLESS, NO_SOUND, UNTIMED, TAP_ONLY }
internal enum class Variant { BETA, LOCAL }
internal data class Artifact(val variant: Variant, val sha256: String)
internal class Snapshot
internal class Target(val snapshot: Snapshot, val build: Artifact, packs: Map<String, Artifact>) {
    val packs: Map<String, Artifact> = java.util.Map.copyOf(packs)
}
internal data class Run(
    val target: Target, val id: String, val season: Season, val passed: Boolean, val episodes: List<String>
)
internal data class Check(val module: String, val scene: String, val node: String, val rule: String)
internal data class Finding(val target: Target, val check: Check, val violation: Boolean)
internal data class Suppression(val check: Check, val reason: String, val book: Int, val phase: Int)
internal data class ExceptionFile(val target: Target, val rows: List<Suppression>)
internal data class Sample(val kind: String, val id: String)
internal data class Baseline(val sample: Sample, val count: Int)
internal data class Trace(val target: Target, val run: String, val sample: Sample, val actions: List<String>)
internal data class Cause(val target: Target, val sample: Sample, val before: Int, val after: Int, val reason: String)
internal data class Plan(
    val target: Target, val twins: List<String>, val audit: List<Check>,
    val exceptions: List<Suppression>, val phase41: List<Baseline>
)
internal data class Receipts(
    val runs: List<Run>, val audit: List<Finding>, val exceptions: ExceptionFile,
    val traces: List<Trace>, val causes: List<Cause>
)
internal class Result(issues: List<String>, val statement: String?) {
    val errors: List<String> = java.util.List.copyOf(issues)
}

private val digest = Regex("[a-f0-9]{64}")
private val key = Regex("[A-Za-z0-9][A-Za-z0-9_-]*")
private val moduleName = Regex(""":?[A-Za-z0-9_-]+(?::[A-Za-z0-9_-]+)*""")
private val text = Regex("""[\p{L}\p{N}][\p{L}\p{N}\p{M} .,'()!?/-]*""")

/** One completed invocation, compared to an independently supplied plan for that exact snapshot. */
internal fun compare(plan: Plan, receipts: Receipts): Result {
    val errors = mutableListOf<String>()
    fun demand(ok: Boolean, issue: String) {
        if (!ok) errors.add(issue)
    }
    val target = plan.target
    val packs = target.packs
    fun valid(artifact: Artifact) = artifact.variant == Variant.BETA && digest.matches(artifact.sha256)
    fun current(actual: Target) = actual.snapshot === target.snapshot &&
        actual.build == target.build && actual.packs == packs
    demand(valid(target.build), "beta build")
    demand(packs.isNotEmpty() && packs.all { (id, pack) -> key.matches(id) && valid(pack) }, "beta packs")
    demand(plan.twins.size == 6 && plan.twins.all { digest.matches(it) }, "engine twins")
    val seasons = mutableSetOf<Season>()
    val ids = mutableSetOf<String>()
    for ((source, id, season, passed, episodes) in receipts.runs) {
        demand(current(source), "target $season")
        demand(key.matches(id) && ids.add(id), "run id")
        demand(seasons.add(season), "duplicate $season")
        demand(passed, "failed $season")
        demand(episodes == plan.twins, "episode hashes $season")
    }
    demand(seasons.size == Season.entries.size, "season coverage")

    val checks = plan.audit.toSet()
    demand(checks.isNotEmpty() && checks.size == plan.audit.size && checks.all { (module, scene, node, rule) ->
        moduleName.matches(module) && listOf(scene, node, rule).all { key.matches(it) }
    }, "audit manifest")
    val covered = mutableSetOf<Check>()
    val violations = mutableSetOf<Check>()
    for ((source, check, violation) in receipts.audit) {
        demand(current(source), "audit target")
        demand(covered.add(check), "duplicate check $check")
        if (violation) violations.add(check)
    }
    demand(covered == checks, "audit coverage")
    val file = receipts.exceptions
    demand(current(file.target), "exceptions target")
    val allowed = plan.exceptions.associateBy { it.check }
    demand(allowed.size == plan.exceptions.size, "duplicate suppression")
    demand(file.rows.size == allowed.size && file.rows.associateBy { it.check } == allowed, "exceptions changed")
    for (check in violations - allowed.keys) errors.add("unexcepted $check")
    for (check in allowed.keys - violations) errors.add("stale $check")
    for ((check, reason, book, phase) in plan.exceptions) {
        demand(text.matches(reason) && book in 3..4 && phase > 0, "invalid suppression $check")
    }

    val before = mutableMapOf<Sample, Int>()
    for ((sample, count) in plan.phase41) {
        demand(key.matches(sample.kind) && key.matches(sample.id) && count > 0, "baseline sample")
        demand(before.put(sample, count) == null, "duplicate baseline $sample")
    }
    val sightless = receipts.runs.singleOrNull { it.season == Season.SIGHTLESS }
    val after = mutableMapOf<Sample, Int>()
    for ((source, run, sample, actions) in receipts.traces) {
        demand(current(source) && run == sightless?.id, "trace source $sample")
        demand(actions.isNotEmpty() && actions.none { it.isBlank() }, "empty action $sample")
        demand(after.put(sample, actions.size) == null, "duplicate trace $sample")
    }
    demand(before.isNotEmpty() && before.keys == after.keys, "sample coverage")
    val causes = mutableMapOf<Sample, String>()
    for ((source, sample, old, new, reason) in receipts.causes) {
        demand(current(source) && before[sample] == old && after[sample] == new &&
            old < new && text.matches(reason), "invalid cause $sample")
        demand(causes.put(sample, reason) == null, "duplicate cause $sample")
    }
    for ((sample, count) in after) {
        val old = before[sample] ?: continue
        if (count > old) demand(sample in causes, "missing cause $sample")
    }
    if (errors.isNotEmpty()) return Result(errors, null)

    val statement = buildString {
        appendLine("Synthetic beta build ${target.build.sha256}")
        for ((name, artifact) in packs.toSortedMap()) appendLine("Pack $name ${artifact.sha256}")
        appendLine("Synthetic seasons ${seasons.size}/4 with six episode hashes each")
        val scenes = checks.distinctBy { it.module to it.scene }.size
        val nodes = checks.distinctBy { Triple(it.module, it.scene, it.node) }.size
        appendLine("Audit of $scenes scenes, $nodes nodes and ${checks.size} checks")
        appendLine("Open exceptions (${violations.size})")
        for (entry in plan.exceptions.sortedBy { it.check.toString() }) {
            val (module, scene, node, rule) = entry.check
            appendLine("Pending $module/$scene/$node/$rule in Book ${entry.book} phase ${entry.phase}. ${entry.reason}")
        }
        appendLine()
        appendLine("| Kind | Samples | Phase 41 median | Beta median | Phase 41 worst | Beta worst |")
        appendLine("| --- | ---: | ---: | ---: | ---: | ---: |")
        val groups = before.keys.groupBy { it.kind }.toSortedMap()
        for ((kind, samples) in groups) {
            val old = samples.map(before::getValue).sorted()
            val new = samples.map(after::getValue).sorted()
            appendLine("| $kind | ${samples.size} | ${median(old)} | ${median(new)} | ${old.last()} | ${new.last()} |")
        }
        if (causes.isNotEmpty()) appendLine()
        for (sample in causes.keys.sortedWith(compareBy({ it.kind }, { it.id }))) {
            val change = "rose from ${before[sample]} to ${after[sample]}"
            appendLine("- ${sample.kind}/${sample.id} $change. ${causes[sample]}")
        }
    }
    return Result(emptyList(), statement)
}

private fun median(sorted: List<Int>): String {
    val middle = sorted[(sorted.size - 1) / 2].toLong() + sorted[sorted.size / 2]
    return (middle / 2).toString() + if (middle % 2L == 0L) "" else ".5"
}
