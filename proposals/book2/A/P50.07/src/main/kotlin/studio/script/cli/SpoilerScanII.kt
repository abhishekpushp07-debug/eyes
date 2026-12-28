package studio.script.cli

import java.io.PrintStream
import java.text.Normalizer

/** Scan decoded text after extraction. The caller supplies an independent inventory. */
internal object SpoilerScanII {
    enum class Surface { BUNDLE, PACK, TABLE, DOC, SCHEMA, TRACKED }

    data class Target(val surface: Surface, val path: String) {
        override fun toString() = surface.name
    }

    class Inputs(
        val plan: String,
        val episodes: Map<Int, String>,
        val builderNotes: List<String>,
        val artNotes: List<String>,
        val sidecarKeys: List<String>,
        val builderNames: List<String>,
    )

    private val spaces = Regex("""(?U)\s+""")
    private val words = Regex("""[\p{L}\p{M}\p{N}]+""")
    private val format = Regex("""\p{Cf}""")

    private fun fold(text: String): String =
        Normalizer.normalize(text.replace(format, ""), Normalizer.Form.NFKC)
            .uppercase().replace(spaces, " ").trim()

    private fun tokens(text: String) = words.findAll(text).joinToString(" ") { it.value }

    // Keep only minimal absent spans. Any longer absent span contains one of these.
    private fun terms(lines: List<String>, shipped: List<String>): Set<String> = buildSet {
        for (line in lines) {
            var prefix = ""
            for (word in line.split(' ')) {
                var phrase = if (prefix.isEmpty()) word else "$prefix $word"
                var missing = ""
                while (phrase.isNotEmpty() && shipped.none { " $phrase " in it }) {
                    missing = phrase
                    phrase = phrase.substringAfter(' ', "")
                }
                if (missing.isNotEmpty()) add(" $missing ")
                prefix = phrase
            }
        }
    }

    private fun validPath(path: String): Boolean =
        '\\' !in path && path.none { it.isISOControl() } &&
            path.split('/').none { it.isBlank() || it == "." || it == ".." }

    fun scan(
        inputs: Inputs,
        privateRoot: String,
        expected: Set<Target>,
        decoded: Iterable<Pair<Target, String>>,
        out: PrintStream,
    ): Boolean {
        fun report(status: String, count: Int): Boolean {
            out.println("terms=$count result=$status")
            return status == "clear"
        }

        val plan = inputs.plan.lines().map { tokens(fold(it)) }.filter { it.isNotEmpty() }
        val shipped = inputs.episodes.values.map { tokens(fold(it)) }
        val groups = listOf(inputs.builderNotes, inputs.artNotes, inputs.sidecarKeys, inputs.builderNames)
        val markers = groups.flatten().map(::fold)
        if (plan.isEmpty() || inputs.episodes.keys != (1..6).toSet() || shipped.any { it.isEmpty() } ||
            groups.any { it.isEmpty() } || markers.any { it.isEmpty() } || !validPath(privateRoot)
        ) return report("incomplete", 0)

        val terms = terms(plan, shipped.map { " $it " })
        val remaining = expected.toMutableSet()
        if (Surface.entries.any { surface -> remaining.none { it.surface == surface } }) {
            return report("incomplete", terms.size)
        }

        fun containsHit(value: String): Boolean {
            val folded = fold(value)
            if (markers.any { it in folded }) return true
            val text = " ${tokens(folded)} "
            return terms.any { it in text }
        }

        var blocked = false
        for ((target, body) in decoded) {
            if (!remaining.remove(target) || !validPath(target.path)) return report("incomplete", terms.size)
            if (target.surface == Surface.TRACKED && target.path.startsWith("$privateRoot/")) continue
            if (body.isBlank()) return report("incomplete", terms.size)
            if (containsHit(target.path) || containsHit(body)) blocked = true
        }
        return report(
            when {
                remaining.isNotEmpty() -> "incomplete"
                blocked -> "blocked"
                else -> "clear"
            },
            terms.size,
        )
    }
}
