package studio.sim

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Files
import java.nio.file.Path

/** Use the same numeric rows in both formats. No player or story text is included. */
internal fun PlaytestResult.write(
    directory: Path,
    request: SimRequest,
) {
    Files.createDirectories(directory)
    val selected = episodes.indices.filter { request.episode == null || it.inc() == request.episode }
    val stats = selected.map { row(it) }
    val text = SimReport.markdown(this, request, selected)
    val json =
        buildJsonObject {
            put("runs", request.runs)
            put("seed", request.seed)
            put("successful", summary(request).successful)
            summaryHash?.let { put("summaryHash", it) }
            put("ruleFailures", failures.rules)
            put("invariantFailures", failures.invariants)
            put("invariantInterval", INVARIANT_INTERVAL)
            put("sampledSteps", report.sampledSteps)
            put("lostOpportunities", report.lost)
            report.failures.firstOrNull()?.let { failure ->
                put("failureEpisode", failure.episode)
                put("failureRun", failure.run)
                put("failureSeed", failure.seed)
                failure.diagnosis?.location?.let {
                    put("failureLine", it.source.line)
                    put("failureOp", it.op)
                }
            }
            put("episodes", JsonArray(stats))
        }
    Files.writeString(directory.resolve("index.md"), text)
    Files.writeString(directory.resolve("index.json"), json.toString())
    writeFailure(directory.resolve("failure.journal"), report.failures.firstOrNull())
}

/** Questions of one episode that somebody came to and could not answer from what he had. */
internal fun PlaytestResult.guesses(index: Int): List<String> =
    proofs
        .getOrNull(index)
        .orEmpty()
        .filter { it.without > ZERO }
        .map { it.sentence() }

private fun PlaytestResult.row(index: Int): JsonObject =
    buildJsonObject {
        val item = episodes[index]
        val coverage = item.coverage
        put("episode", index.inc())
        Stop.entries.forEach { stop -> put(stop.name, report.stops[index][stop] ?: ZERO) }
        put("ops", coverage.executed)
        put("totalOps", coverage.total)
        put("branchSides", coverage.branches.values.sumOf { it.size })
        put("possibleBranchSides", coverage.branches.size * TWO)
        put("options", coverage.options.values.count { it > ZERO })
        put("totalOptions", coverage.options.size)
        put("carries", item.carries.distinct)
        put(
            "unreachableLines",
            JsonArray(coverage.unreachable.map { JsonPrimitive("${it.lines.first}-${it.lines.last}") }),
        )
        val lines = content[index]
        put("deadLineCount", lines.deadCount)
        put("rareLineCount", lines.rareCount)
        put("deadLines", JsonArray(lines.dead.map { JsonPrimitive(it.position()) }))
        put("rareLines", JsonArray(lines.rare.map { JsonPrimitive(it.position()) }))
        put("dominantChoices", JsonArray(item.notes.choices.map(::JsonPrimitive)))
        put("missableProofs", JsonArray(item.notes.proofs.map(::JsonPrimitive)))
        guesses(index).takeIf { it.isNotEmpty() }?.let { put("beforeTheirProof", JsonArray(it.map(::JsonPrimitive))) }
        put("unsetFlags", JsonArray(item.notes.flags.map(::JsonPrimitive)))
        put("endingRules", JsonArray(item.notes.rules.map(::JsonPrimitive)))
        if (report.stops[index].keys == setOf(Stop.ENDED)) {
            val counts = item.audience.endingCounts.map { JsonArray(it.map(::JsonPrimitive)) }
            put("endingCounts", JsonArray(counts))
        }
        put("seasonRules", JsonArray(item.notes.season.map(::JsonPrimitive)))
        item.words?.let(::words)
    }

private fun JsonObjectBuilder.words(words: ReadingRange) {
    put("minimumWords", words.minimum)
    put("medianWords", words.median)
    put("maximumWords", words.maximum)
    put("minimumMinutes", words.minimumMinutes)
    put("medianMinutes", words.medianMinutes)
    put("maximumMinutes", words.maximumMinutes)
}

private const val ZERO = 0
private const val TWO = 2
