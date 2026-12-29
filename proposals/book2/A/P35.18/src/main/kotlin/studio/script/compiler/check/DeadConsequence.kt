package studio.script.compiler.check

/** P35.18. Inspect one complete resolved season. Findings are advisory and contain no body text. */
internal object DeadConsequence {
    data class Site(val episode: Int, val line: Int, val option: Int = 0) : Comparable<Site> {
        init {
            require(episode > 0 && line > 0 && option >= 0)
        }
        override fun compareTo(other: Site): Int = compareValuesBy(this, other, Site::episode, Site::line, Site::option)
        override fun toString(): String = "E$episode/L$line" + if (option == 0) "" else "/O$option"
    }

    // identity preserves non-text semantics such as sender, cue id and resolved context.
    enum class Kind { TEXT, CUE, NOTE }
    data class Item(val kind: Kind, val identity: String, val text: String = "") {
        val perceptible: Boolean get() = kind == Kind.CUE || kind == Kind.TEXT && text.isNotBlank()
    }

    // One map entry per distinct FlagExpr term. True means negated.
    data class Block(
        val open: Site,
        val endLine: Int,
        val context: String,
        val negated: Map<String, Boolean>,
        val body: List<Item>,
    ) {
        init {
            require(endLine > open.line && negated.isNotEmpty())
        }
    }

    data class Option(val site: Site, val flags: Set<String>)
    data class Choice(val site: Site, val options: List<Option>)
    enum class Pattern { IDENTICAL, EMPTY, IMPERCEPTIBLE, EVERY_OPTION }
    data class Warning(val pattern: Pattern, val flag: String?, val sites: List<Site>) {
        fun render(): String = "WARNING $pattern" + (flag?.let { " flag=$it" } ?: "") + " " + sites.joinToString(" ")
    }

    class Review(rows: List<Warning>) {
        val warnings: List<Warning> = java.util.List.copyOf(rows)
        val count: Int get() = warnings.size
        val sheet: String = buildString {
            appendLine("Warnings: $count")
            warnings.forEach { appendLine(it.render()) }
        }
    }

    private data class Match(val episode: Int, val context: String, val flag: String, val body: List<Item>)

    /** Supply Fold::normalize at integration. Read perceptibility before folding away e.g. punctuation. */
    fun inspect(blocks: List<Block>, choices: List<Choice>, fold: (String) -> String): Review {
        val warnings = mutableListOf<Warning>()
        val setters = mutableMapOf<String, Site>()
        for (choice in choices.sortedBy { it.site }) {
            val options = choice.options.sortedBy { it.site }
            val assignments = mutableMapOf<String, MutableList<Site>>()
            for ((index, option) in options.withIndex()) {
                val site = option.site
                require(site.episode == choice.site.episode && site.line >= choice.site.line)
                require(index == 0 || options[index - 1].site != site) { "duplicate option site" }
                for (flag in option.flags) {
                    setters.merge(flag, site, ::minOf)
                    assignments.getOrPut(flag) { mutableListOf() }.add(site)
                }
            }
            if (options.size < 2) continue
            for ((flag, sites) in assignments) {
                if (sites.size == options.size) {
                    warnings += Warning(Pattern.EVERY_OPTION, flag, buildList {
                        add(choice.site)
                        addAll(sites)
                    })
                }
            }
        }

        val readers = mutableMapOf<String, MutableList<Block>>()
        val pairs = mutableMapOf<Pair<Match, Boolean>, MutableList<Site>>()
        for (block in blocks.sortedBy { it.open }) {
            for (flag in block.negated.keys) readers.getOrPut(flag) { mutableListOf() }.add(block)
            if (block.body.isEmpty()) {
                val close = Site(block.open.episode, block.endLine)
                warnings += Warning(Pattern.EMPTY, null, java.util.List.of(block.open, close))
            }
            // A conjunction of distinct literals has a conjunctive complement only for one literal.
            val (flag, negative) = block.negated.entries.singleOrNull() ?: continue
            val body = block.body.map { it.copy(text = fold(it.text)) }
            val match = Match(block.open.episode, block.context, flag, body)
            for (other in pairs[match to !negative].orEmpty()) {
                warnings += Warning(Pattern.IDENTICAL, flag, java.util.List.of(other, block.open))
            }
            pairs.getOrPut(match to negative) { mutableListOf() }.add(block.open)
        }

        for ((flag, reads) in readers) {
            val first = setters[flag] ?: continue
            if (reads.any { it.open.episode > first.episode } && reads.none { it.body.any(Item::perceptible) }) {
                warnings += Warning(Pattern.IMPERCEPTIBLE, flag, buildList {
                    add(first)
                    reads.mapTo(this) { it.open }
                })
            }
        }
        val order = compareBy<Warning>({ it.sites.first() }, { it.sites[1] }, { it.pattern }, { it.flag })
            .thenBy(Warning::render)
        return Review(warnings.sortedWith(order))
    }
}
