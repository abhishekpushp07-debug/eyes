package studio.script.cli

import studio.script.compiler.report.MediaBudget
import java.io.IOException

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

    data class Picture(
        val id: String,
        val state: State,
        val issues: Set<Issue>,
        val uncheckedPairs: Set<String> = emptySet(),
        val depthWanted: Boolean = false,
        val depthPresent: Boolean = false,
    )

    private data class Problem(val episode: Int?, val asset: String, val fix: String, val malformed: Boolean = false)

    private fun valid(value: String): Boolean =
        value.isNotBlank() && value.none { it.isISOControl() || it == '\u2028' || it == '\u2029' } &&
            value.codePoints().noneMatch { it in 0xd800..0xdfff }

    private fun String.quoted() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    fun run(
        args: Array<String>,
        budget: MediaBudget,
        pictures: Map<Int, List<Picture>>,
        output: Appendable,
        json: Appendable,
    ): Int {
        fun reject(message: String, code: Int): Int = try {
            output.appendLine(message)
            code
        } catch (_: IOException) {
            1
        }
        fun usage() = reject("Usage: studioc art status [--episode N] [--release]", 2)
        if (args.take(2) != listOf("art", "status")) return usage()
        var filter: Int? = null
        var release = false
        var i = 2
        while (i < args.size) {
            when (args[i++]) {
                "--episode" -> {
                    if (filter != null) return usage()
                    val n = args.getOrNull(i++)?.toIntOrNull() ?: return usage()
                    if (n < 1 || n.toString() != args[i - 1]) return usage()
                    filter = n
                }
                "--release" -> if (release) return usage() else release = true
                else -> return usage()
            }
        }
        if (pictures.keys != budget.rows.map { it.number }.toSet() ||
            budget.rows.any { row -> row.assets.any { !valid(it.path) } } ||
            pictures.values.any { images ->
                images.distinctBy { it.id }.size != images.size ||
                    images.any { image -> !valid(image.id) || image.uncheckedPairs.any { !valid(it) } }
            }
        ) {
            return reject("Invalid episode or picture inventory", 1)
        }
        if (filter != null && filter !in pictures) return usage()

        val problems = mutableListOf<Problem>()
        val rows = mutableListOf<Map<String, Long>>()
        for (episode in budget.rows) {
            val n = episode.number
            val images = pictures.getValue(n).sortedBy { it.id }
            val pairs = mutableSetOf<String>()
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
                for (pair in image.uncheckedPairs.sorted()) {
                    if (pairs.add(pair)) problems += Problem(n, id, "Run the pair check for $pair")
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
                "uncheckedPairs" to pairs.size.toLong(),
                "depthWanted" to count { it.depthWanted },
                "depthPresent" to count { it.depthPresent },
                "mediaBytes" to episode.total,
                "budgetBytes" to MediaBudget.EPISODE_BYTES,
            )
        }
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
