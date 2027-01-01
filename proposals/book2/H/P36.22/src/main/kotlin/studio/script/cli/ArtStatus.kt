package studio.script.cli

import studio.script.compiler.check.VisibleArt
import studio.script.compiler.report.MediaBudget
import java.io.IOException
import java.util.IllformedLocaleException
import java.util.Locale

/** Build-only report for a selected season. Resolve all uses of an ID before calling. */
internal object ArtStatus {
    enum class State { PRESENT, MISSING, PLACEHOLDER, APPROVED_PLACEHOLDER }

    enum class Issue(val fix: String, val malformed: Boolean = false) {
        OVER_LIMIT("Reduce the image to the file limit"),
        PROVENANCE("Supply the intake sidecar"),
        ALT("Request alternative text from the writer"),
        REGIONS("Bind all required question regions"),
        INVALID_SOURCE("Repeat intake and verify the sidecar and checksum", true),
        INVALID_BINDING("Correct the compiler errors in the art binding", true),
    }

    data class Source(val path: String, val sha256: String)
    data class Use(val episode: Int, val id: String, val ordinal: Int, val source: Source?)
    data class AltCheck(
        val use: Use,
        val language: String,
        val errors: List<String>,
        val missing: Boolean? = null,
    )
    // Capture once per resolution, before checking translations. Identity separates otherwise identical editions.
    class Script(languages: Set<String>, visibleIds: Map<Int, List<String>>) {
        private val declared = languages.toSet()
        private val episodes = visibleIds.mapValues { (_, ids) -> ids.groupingBy { it }.eachCount() }

        fun matches(pictures: Map<Int, List<Picture>>, alt: AltInventory): Boolean {
            if (alt.script !== this || declared != alt.languages || episodes.keys != pictures.keys) return false
            var remaining = alt.uses.size.toLong()
            for ((n, images) in pictures) {
                val counts = episodes.getValue(n)
                if (images.size != counts.size) return false
                for (image in images) {
                    val size = counts[image.id] ?: return false
                    for (ordinal in 0 until size) if (Use(n, image.id, ordinal, image.source) !in alt.uses) return false
                    remaining -= size
                }
            }
            return remaining == 0L
        }
    }

    data class AltInventory(
        val languages: Set<String>,
        val uses: Set<Use>,
        val checks: List<AltCheck>,
        val script: Script? = null,
    )

    data class PairUse(val earlier: Boolean, val blockSha256: String)
    data class Member(val id: String, val source: Source) {
        fun matches(image: Picture) = id == image.id && source == image.source
    }
    data class PairResult(val earlier: Member, val later: Member, val blockSha256: String, val exit: Int)

    data class Picture(
        val id: String,
        val state: State,
        val issues: Set<Issue>,
        val source: Source?,
        val pairs: Map<String, PairUse> = emptyMap(),
        val depthWanted: Boolean = false,
        val depthPresent: Boolean = false,
    )

    private data class Problem(val episode: Int?, val asset: String, val fix: String, val malformed: Boolean = false)

    private val digest = Regex("[0-9a-f]{64}")

    // Join before grouping by picture. One optional use cannot clear another use or language.
    private fun altIssues(alt: AltInventory): Map<Pair<Int, String>, Set<Issue>>? {
        val locales = try {
            alt.languages.map { Locale.Builder().setLanguageTag(it).build() }
        } catch (_: IllformedLocaleException) {
            return null
        }
        if (locales.isEmpty() || locales.any { it.language.isEmpty() } || locales.distinct().size != locales.size) {
            return null
        }
        if (alt.checks.size.toLong() != alt.uses.size.toLong() * locales.size) return null
        // Equal keys can outlive a translation edit. Match the instance captured before checking.
        val current = alt.uses.associateBy { it }
        val seen = mutableSetOf<Pair<Use, String>>()
        val issues = mutableMapOf<Pair<Int, String>, MutableSet<Issue>>()
        for (check in alt.checks) {
            val use = check.use
            if (current[use] !== use || check.language !in alt.languages || !seen.add(use to check.language)) {
                return null
            }
            val row = issues.getOrPut(use.episode to use.id) { mutableSetOf() }
            // A rejected decorative mark has the same code with or without text.
            if (check.missing == null && "ASSET_ALT_NOT_DECORATIVE" in check.errors) return null
            val missing = check.missing ?: ("ASSET_ALT_MISSING" in check.errors)
            if (missing) {
                if ("ASSET_ALT_MISSING" !in check.errors && "ASSET_ALT_NOT_DECORATIVE" !in check.errors) return null
                row += Issue.ALT
            }
            for (code in check.errors) when (code) {
                "ASSET_ALT_MISSING" -> if (!missing) return null
                "ASSET_ALT_NOT_DECORATIVE", "ASSET_ALT_TOO_LONG", "ASSET_ALT_PREFIX", "BIND_REGION_LABEL_LEAKS" ->
                    row += Issue.INVALID_BINDING
                else -> return null
            }
        }
        return issues
    }

    private fun valid(value: String): Boolean =
        value.isNotBlank() && value.none { it.isISOControl() || it == '\u2028' || it == '\u2029' } &&
            value.codePoints().noneMatch { it in 0xd800..0xdfff }

    private fun String.quoted() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun Appendable.reject(message: String, code: Int): Int = try {
        appendLine(message)
        code
    } catch (_: IOException) {
        1
    }

    private fun Appendable.usage() = reject("Usage: studioc art status [--episode N] [--release]", 2)

    private data class Options(val filter: Int?, val release: Boolean) {
        fun accepts(pictures: Map<Int, *>) = filter == null || filter in pictures
    }

    private fun parse(args: Array<String>): Options? {
        if (args.take(2) != listOf("art", "status")) return null
        var filter: Int? = null
        var release = false
        var i = 2
        while (i < args.size) {
            when (args[i++]) {
                "--episode" -> {
                    if (filter != null) return null
                    val n = args.getOrNull(i++)?.toIntOrNull() ?: return null
                    if (n < 1 || n.toString() != args[i - 1]) return null
                    filter = n
                }
                "--release" -> if (release) return null else release = true
                else -> return null
            }
        }
        return Options(filter, release)
    }

    /** Capture the current script and source join before requesting fresh compiler findings. */
    fun runCurrent(
        args: Array<String>,
        files: Map<Int, List<MediaBudget.Asset>>,
        pictures: Map<Int, List<Picture>>,
        output: Appendable,
        json: Appendable,
        provenance: Map<Source, String?>,
        pairResults: Map<Pair<Int, String>, PairResult>,
        current: VisibleArt,
    ): Int {
        val options = parse(args) ?: return output.usage()
        if (!options.accepts(pictures)) return output.usage()
        val languages = current.languages
        val roster = current.visibleIds
        val script = Script(languages, roster)
        fun report(alt: AltInventory?) =
            report(options, files, pictures, output, json, provenance, pairResults, alt, script)
        val uses = mutableMapOf<Triple<Int, String, Int>, Use>()
        for ((episode, ids) in roster) {
            val images = pictures[episode]?.associateBy { it.id } ?: return report(null)
            val counts = mutableMapOf<String, Int>()
            for (id in ids) {
                val image = images[id] ?: return report(null)
                val ordinal = counts[id] ?: 0
                counts[id] = ordinal + 1
                uses[Triple(episode, id, ordinal)] = Use(episode, id, ordinal, image.source)
            }
        }
        val rows = current.check() ?: return report(null)
        val checks = rows.map { row ->
            val use = uses[Triple(row.episode, row.id, row.ordinal)] ?: return report(null)
            AltCheck(use, row.language, row.errors, row.missing)
        }
        return report(AltInventory(languages, uses.values.toSet(), checks, script))
    }

    fun run(
        args: Array<String>,
        files: Map<Int, List<MediaBudget.Asset>>,
        pictures: Map<Int, List<Picture>>,
        output: Appendable,
        json: Appendable,
        provenance: Map<Source, String?>,
        pairResults: Map<Pair<Int, String>, PairResult>,
        alt: AltInventory? = null,
        script: Script? = null,
    ): Int {
        val options = parse(args) ?: return output.usage()
        return report(options, files, pictures, output, json, provenance, pairResults, alt, script)
    }

    private fun report(
        options: Options,
        files: Map<Int, List<MediaBudget.Asset>>,
        pictures: Map<Int, List<Picture>>,
        output: Appendable,
        json: Appendable,
        provenance: Map<Source, String?>,
        pairResults: Map<Pair<Int, String>, PairResult>,
        alt: AltInventory?,
        script: Script?,
    ): Int {
        val (filter, release) = options
        fun invalid() = output.reject("Invalid episode or picture inventory", 1)
        if (files.isEmpty() || pictures.keys != files.keys) return invalid()
        // Inspect all paths before MediaBudget collapses aliases of the same blob.
        val sources = mutableSetOf<Source>()
        for ((number, assets) in files) {
            val images = pictures.getValue(number)
            if (assets.any { !valid(it.path) } || images.distinctBy { it.id }.size != images.size) return invalid()
            val measured = assets.filter { it.kind == "image" }.map { Source(it.path, it.sha256) }.toSet()
            if (measured != images.mapNotNull { it.source }.toSet()) return invalid()
            for (image in images) {
                if (!valid(image.id) || image.pairs.keys.any { !valid(it) } ||
                    (image.state == State.PRESENT && image.source == null) ||
                    (image.state == State.MISSING && image.source != null)
                ) return invalid()
            }
            sources += measured
        }
        if (sources != provenance.keys) return invalid()
        if (script == null || alt == null || !script.matches(pictures, alt)) return invalid()
        val findings = altIssues(alt) ?: return invalid()
        val budget = try {
            MediaBudget(files)
        } catch (_: IllegalArgumentException) {
            return invalid()
        } catch (_: ArithmeticException) {
            return invalid()
        }
        if (!options.accepts(pictures)) return output.usage()

        val remainingChecks = pairResults.toMutableMap()
        val problems = mutableListOf<Problem>()
        val rows = mutableListOf<Map<String, Long>>()
        for (episode in budget.rows) {
            val n = episode.number
            val images = pictures.getValue(n).sortedBy { it.id }.map { input ->
                val image = input.copy(issues = input.issues + findings[n to input.id].orEmpty())
                // P36.03 returns sparse findings. The adapter must include checked paths with a null result.
                when (image.source?.let { provenance.getValue(it) }) {
                    null -> image
                    "ASSET_PROVENANCE_MISSING" -> image.copy(issues = image.issues + Issue.PROVENANCE)
                    "ASSET_PROVENANCE_INVALID", "ASSET_CHECKSUM_MISMATCH" ->
                        image.copy(issues = image.issues + Issue.INVALID_SOURCE)
                    else -> return output.reject("Unknown provenance finding", 1)
                }
            }
            val pairs = mutableMapOf<String, MutableList<Picture>>()
            for (image in images) {
                val id = image.id
                when (image.state) {
                    State.MISSING -> problems += Problem(n, id, "Supply the missing image")
                    State.PLACEHOLDER -> problems += Problem(n, id, "Replace the placeholder or obtain owner approval")
                    else -> Unit
                }
                for (issue in image.issues.sortedBy { it.ordinal }) {
                    problems += Problem(n, id, issue.fix, issue.malformed)
                }
                for (pair in image.pairs.keys.sorted()) pairs.getOrPut(pair) { mutableListOf() }.add(image)
            }
            var unchecked = 0L
            for ((pair, members) in pairs) {
                val result = remainingChecks.remove(n to pair)
                val id = members.first().id
                val earlier = members.singleOrNull { it.pairs.getValue(pair).earlier }
                val later = members.singleOrNull { !it.pairs.getValue(pair).earlier }
                val block = earlier?.pairs?.getValue(pair)?.blockSha256
                when {
                    earlier == null || later == null -> {
                        unchecked++
                        problems += Problem(n, id, "Bind exactly two pictures for pair $pair", true)
                    }
                    block == null || !digest.matches(block) || later.pairs.getValue(pair).blockSha256 != block ->
                        return output.reject("Invalid pair binding", 1)
                    result == null -> {
                        unchecked++
                        problems += Problem(n, id, "Run the pair check for $pair")
                    }
                    result.exit !in 0..1 || members.any { it.state != State.PRESENT } -> {
                        unchecked++
                        problems += Problem(n, id, "Verify inputs and rerun the pair check for $pair", true)
                    }
                    result.blockSha256 != block || !result.earlier.matches(earlier) || !result.later.matches(later) ->
                        return output.reject("Pair result does not match current inputs", 1)
                    result.exit == 1 -> problems += Problem(n, id, "Correct the differences and recheck pair $pair")
                }
            }
            if (episode.overLimit) {
                val fix = "Reduce episode media to ${MediaBudget.EPISODE_BYTES} bytes"
                problems += Problem(n, episode.assets.first().path, fix)
            }
            if (filter != null && n != filter) continue
            fun count(test: (Picture) -> Boolean) = images.count(test).toLong()
            rows += linkedMapOf(
                "episode" to n.toLong(),
                "needed" to images.size.toLong(),
                "present" to count { it.state == State.PRESENT },
                "placeholders" to count { it.state == State.PLACEHOLDER || it.state == State.APPROVED_PLACEHOLDER },
                "overLimit" to count { Issue.OVER_LIMIT in it.issues },
                "noProvenance" to count { Issue.PROVENANCE in it.issues },
                "noAlt" to count { Issue.ALT in it.issues },
                "noRegions" to count { Issue.REGIONS in it.issues },
                "uncheckedPairs" to unchecked,
                "depthWanted" to count { it.depthWanted },
                "depthPresent" to count { it.depthPresent },
                "mediaBytes" to episode.total,
                "budgetBytes" to MediaBudget.EPISODE_BYTES,
            )
        }
        if (remainingChecks.isNotEmpty()) return output.reject("Unbound pair result", 1)
        if (budget.overAverage) {
            val largest = budget.rows.flatMap { it.assets }.maxBy { it.size }
            problems += Problem(null, largest.path, "Reduce season average to ${MediaBudget.AVERAGE_BYTES} bytes")
        }
        val visible = problems.filter { filter == null || it.episode == null || it.episode == filter }
        val code = if (problems.any { release || it.malformed }) 1 else 0
        val data = rows.joinToString(",") { row ->
            row.entries.joinToString(",", "{", "}") { (key, value) -> "${key.quoted()}:$value" }
        }
        val details = visible.joinToString(",") {
            """{"episode":${it.episode},"asset":${it.asset.quoted()},"fix":${it.fix.quoted()}}"""
        }
        val total = problems.size
        try {
            output.appendLine(rows.first().keys.joinToString("\t"))
            for (row in rows) output.appendLine(row.values.joinToString("\t"))
            for (p in visible) output.appendLine("${p.episode ?: "season"}\t${p.asset}\t${p.fix}")
            output.appendLine("Season problems: $total (showing ${visible.size})")
            json.appendLine("""{"episodes":[$data],"problems":[$details],"seasonProblems":$total,"exitCode":$code}""")
        } catch (_: IOException) {
            return 1
        }
        return code
    }
}
