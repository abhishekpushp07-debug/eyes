package studio.script.cli

/** The report for the gate of the season instead of the page for whoever makes the files. */
internal const val MISSING_REPORT = "missing --json"
internal const val MEDIA_REPORT = "media --json"

internal data class Args(
    val command: String,
    val operands: List<String>,
    val out: String? = null,
    val flags: Set<String> = emptySet(),
    val span: EpisodeSpan? = null,
) {
    companion object {
        private const val FIRST_OPERAND = 1
        private const val DIFF_OPERANDS = 2
        private const val EPISODES = "--episodes"
        private val commands =
            setOf(
                "check",
                "compile",
                "stats",
                "missing",
                "threads",
                "endings",
                "art-brief",
                "voice-brief",
                "writing-brief",
                "needs",
                "clues",
                "branches",
                "days",
                "ledger",
                "media",
                "explain",
                "doctor",
                "diff",
                "save",
            )
        private val reports = setOf("missing", "media")
        private val briefs = setOf("art-brief", "voice-brief", "writing-brief", "needs", "clues", "branches")

        /** What may be asked for besides. Some pages hold words of the story only then. */
        private val extra = mapOf("clues" to "--words", "branches" to "--words", "media" to "--ask")

        fun parse(values: Array<String>): Args? {
            val command = values.firstOrNull() ?: return null
            val rest = values.drop(FIRST_OPERAND)
            return when {
                command == "story" && rest.firstOrNull() == "check" -> loose(rest.drop(FIRST_OPERAND))
                command == "check" && "--loose" in rest -> loose(rest)
                command == "needs" && EPISODES in rest -> needs(rest)
                command in commands -> standard(command, rest)
                else -> null
            }
        }

        private fun standard(
            command: String,
            rest: List<String>,
        ): Args? {
            if (command == "save") return save(rest.iterator())
            if (command == "diff") return diff(rest)
            if (command in reports && rest.lastOrNull() == "--json") {
                return standard("$command --json", rest.dropLast(FIRST_OPERAND))
            }
            // The report of the season is written every time. The word says so for the scripts that ask for it.
            if (command == "endings" &&
                rest.lastOrNull() == "--json"
            ) {
                return standard(command, rest.dropLast(FIRST_OPERAND))
            }
            if (command != "compile") {
                val (flags, plain) = rest.partition { it.startsWith("--") }
                if (flags.any { it != extra[command] }) return null
                val operands = if (command in briefs && plain.isEmpty()) listOf(".") else plain
                return operands.singleOrNull()?.let { Args(command, operands, flags = flags.toSet()) }
            }
            return compile(rest)
        }

        private fun loose(rest: List<String>): Args? {
            val options = rest.iterator()
            var folder: String? = null
            var report: String? = null
            while (options.hasNext()) {
                val flag = options.next()
                val value = takePath(options)?.takeIf { it.isNotBlank() } ?: return null
                when {
                    flag == "--loose" && folder == null -> folder = value
                    flag == "--report" && report == null -> report = value
                    else -> return null
                }
            }
            return folder?.let { Args("loose", listOf(it), report) }
        }

        /** The title may stand in front of the option or behind it. */
        private fun needs(rest: List<String>): Args? {
            val at = rest.indexOf(EPISODES)
            val span = rest.getOrNull(at.inc())?.let(EpisodeSpan::of) ?: return null
            val title = rest.filterIndexed { index, _ -> index != at && index != at.inc() }.singleOrNull()
            return title?.takeUnless { it.startsWith("--") }?.let { Args("needs", listOf(it), span = span) }
        }

        private fun diff(rest: List<String>): Args? =
            rest
                .takeIf { it.size == DIFF_OPERANDS && it.none { value -> value.startsWith("--") } }
                ?.let { Args("diff", it) }

        private fun save(options: Iterator<String>): Args? {
            val file = takePath(options) ?: return null
            val paths = mutableListOf(file)
            if (options.hasNext()) {
                if (options.next() != "--against") return null
                paths.add(takePath(options) ?: return null)
            }
            return if (options.hasNext()) null else Args("save", paths)
        }

        private fun compile(rest: List<String>): Args? {
            val title = rest.firstOrNull()?.takeUnless { it.startsWith("--") } ?: return null
            val flags = mutableSetOf<String>()
            val options = rest.drop(FIRST_OPERAND).iterator()
            var out: String? = null
            while (options.hasNext()) {
                val option = options.next()
                if (!flags.add(option)) return null
                when (option) {
                    "--release", "--strict" -> Unit
                    "--out" -> out = takePath(options) ?: return null
                    else -> return null
                }
            }
            return Args("compile", listOf(title), out, flags)
        }

        private fun takePath(options: Iterator<String>): String? =
            if (options.hasNext()) options.next().takeUnless { it.startsWith("--") } else null
    }
}
