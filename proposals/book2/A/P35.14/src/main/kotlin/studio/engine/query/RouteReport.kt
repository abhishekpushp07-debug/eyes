package studio.engine.query

/** Developer-only replay of a synthetic, single-flag branch graph. Keep outside the shipped engine. */
internal class RouteReport(packs: List<Pack>, ledger: Ledger) {
    data class Key(val title: String, val publication: String, val episode: Int, val revision: Int)
    data class Pack(val key: Key, val start: String, val steps: Map<String, Step>)

    sealed interface Step
    data object End : Step
    data class Block(val line: Int, val flag: String, val required: Boolean, val enter: String, val skip: String) : Step
    data class Choice(val options: List<Option>, val expiry: Expiry? = null) : Step
    sealed interface Expiry
    data class Marked(val index: Int) : Expiry
    data class Unmarked(val next: String) : Expiry

    data class Option(
        val line: Int,
        val next: String,
        val set: Set<String> = emptySet(),
        val clear: Set<String> = emptySet(),
        val pins: Set<String> = emptySet(),
        val meterDelta: Map<String, Int> = emptyMap(),
        val facts: Map<String, String> = emptyMap(),
    )

    // Independently supplied sites include the option index, even for two setters on one line.
    data class Read(val episode: Int, val block: String, val line: Int, val flag: String, val required: Boolean)
    data class Write(
        val episode: Int,
        val choice: String,
        val index: Int,
        val line: Int,
        val flag: String,
        val set: Boolean,
    )
    data class Ledger(val keys: List<Key>, val reads: List<Read>, val writes: List<Write>)

    // A null index records elapsed time. An explicit zero always records a manual answer.
    data class Input(val choice: String, val index: Int?)
    data class State(
        val flags: Set<String> = emptySet(),
        val pins: Set<String> = emptySet(),
        val meters: Map<String, Int> = emptyMap(),
        val facts: Map<String, String> = emptyMap(),
    )
    data class Finished(val episode: Int, val revision: Int, val inputs: List<Input>, val end: State)
    data class MiniExport(
        val title: String,
        val publication: String,
        val internalOptIn: Boolean,
        val finished: List<Finished>,
        val activeEpisode: Int? = null,
    )

    private val token = Regex("[A-Za-z0-9_.-]{1,80}")
    private val episodes: List<Pack>
    private val edition: Key

    init {
        edition = requireNotNull(packs.firstOrNull()).key
        require(token.matches(edition.title) && token.matches(edition.publication))
        val reads = mutableSetOf<Read>()
        val writes = mutableSetOf<Write>()
        episodes = packs.mapIndexed { position, pack ->
            val ep = position + 1
            require(pack.key == edition.copy(episode = ep, revision = pack.key.revision) && pack.key.revision > 0)
            val graph = pack.steps.toMap()
            require(pack.start in graph && End in graph.values)
            val steps = graph.mapValues { (name, step) ->
                require(token.matches(name))
                when (step) {
                    End -> End
                    is Block -> {
                        require(step.line > 0 && token.matches(step.flag) && step.enter in graph && step.skip in graph)
                        reads.add(Read(ep, name, step.line, step.flag, step.required))
                        step
                    }
                    is Choice -> {
                        val options = step.options.mapIndexed { index, option ->
                            val fixed = option.copy(
                                set = option.set.toSet(),
                                clear = option.clear.toSet(),
                                pins = option.pins.toSet(),
                                meterDelta = option.meterDelta.toMap(),
                                facts = option.facts.toMap(),
                            )
                            require(fixed.line > 0 && fixed.next in graph && fixed.set.none { it in fixed.clear })
                            val names = fixed.set + fixed.clear + fixed.pins + fixed.meterDelta.keys
                            require(names.all(token::matches) && fixed.facts.keys.all(token::matches))
                            require(fixed.facts.values.all(token::matches))
                            for (flag in fixed.set + fixed.clear) {
                                writes.add(Write(ep, name, index, fixed.line, flag, flag in fixed.set))
                            }
                            fixed
                        }
                        require(options.isNotEmpty())
                        when (val expiry = step.expiry) {
                            is Marked -> require(expiry.index in options.indices)
                            is Unmarked -> require(expiry.next in graph)
                            null -> Unit
                        }
                        Choice(options, step.expiry)
                    }
                }
            }
            pack.copy(steps = steps)
        }
        require(episodes.map { it.key } == ledger.keys) { "Edition mismatch" }
        require(ledger.reads.size == reads.size && ledger.reads.toSet() == reads) { "Read sites differ" }
        require(ledger.writes.size == writes.size && ledger.writes.toSet() == writes) { "Write sites differ" }
    }

    fun render(save: MiniExport): String {
        require(save.internalOptIn && save.title == edition.title && save.publication == edition.publication)
        val finished = save.finished.toList()
        require(finished.size <= episodes.size)
        save.activeEpisode?.let { require(it == finished.size + 1 && it <= episodes.size) }
        val flags = mutableSetOf<String>()
        val pins = mutableSetOf<String>()
        val meters = sortedMapOf<String, Int>()
        val facts = sortedMapOf<String, String>()
        return buildString {
            appendLine("SPOILERS | ${edition.title} @${edition.publication}")
            for ((position, result) in finished.withIndex()) {
                val pack = episodes[position]
                require(result.episode == pack.key.episode && result.revision == pack.key.revision)
                appendLine("Episode ${result.episode} @${result.revision}")
                val inputs = result.inputs.toList()
                val timeouts = mutableListOf<String>()
                val visited = mutableSetOf<String>()
                var cursor = pack.start
                var consumed = 0
                var hit = false
                while (true) {
                    // A repeat before another input can never advance this deterministic graph.
                    require(visited.add(cursor)) { "Non-advancing branch cycle" }
                    when (val step = pack.steps.getValue(cursor)) {
                        End -> break
                        is Block -> {
                            if ((step.flag in flags) == step.required) {
                                appendLine("  branch $cursor line ${step.line}")
                                hit = true
                                cursor = step.enter
                            } else {
                                cursor = step.skip
                            }
                        }
                        is Choice -> {
                            val input = requireNotNull(inputs.getOrNull(consumed)) { "Missing choice" }
                            require(input.choice == cursor) { "Choice out of order" }
                            consumed++
                            visited.clear()
                            val index = input.index ?: when (val expiry = step.expiry) {
                                null -> throw IllegalArgumentException("Untimed choice expired")
                                is Unmarked -> {
                                    timeouts.add("$consumed:$cursor:unmarked")
                                    cursor = expiry.next
                                    continue
                                }
                                is Marked -> {
                                    timeouts.add("$consumed:$cursor:marked[${expiry.index}]")
                                    expiry.index
                                }
                            }
                            val option = requireNotNull(step.options.getOrNull(index)) { "Unknown option" }
                            flags.removeAll(option.clear)
                            flags.addAll(option.set)
                            pins.addAll(option.pins)
                            for ((meter, delta) in option.meterDelta) {
                                meters[meter] = Math.addExact(meters[meter] ?: 0, delta)
                            }
                            facts.putAll(option.facts)
                            cursor = option.next
                        }
                    }
                }
                require(consumed == inputs.size) { "Extra choices" }
                require(State(flags, pins, meters, facts) == result.end) { "Finish differs from replay" }
                if (!hit) appendLine("  branches (none)")
                appendLine("  flags ${items(flags.sorted())}")
                appendLine("  pins ${items(pins.sorted())}")
                appendLine("  meters ${items(meters.entries)}")
                appendLine("  timeouts ${items(timeouts)}")
                appendLine("  facts ${items(facts.entries)}")
            }
        }
    }

    private fun items(values: Collection<*>) = values.joinToString(", ").ifEmpty { "(none)" }
}
