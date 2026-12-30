package studio.script.compiler.resolve

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.read.TomlSource
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.regex.PatternSyntaxException

public data class PinRecord(
    val pin: Item.Pin,
    val episode: Int,
    val context: Context,
)

public data class PinRegistry(
    val pins: Map<PinId, PinRecord>,
    val neverRight: Set<PinId>,
    val problems: List<Problem>,
) {
    /** What a player can hold in [episode]. A later paper would give the story away there. */
    internal fun upTo(episode: Int): Map<PinId, PinRecord> = pins.filterValues { it.episode <= episode }

    public companion object {
        private const val KEY = "pinPattern"
        private val defaultPattern = Regex("""\bP\d\d\b""")

        /** Load the optional rule at the read boundary, before scanning a season. */
        public fun pattern(rulesFile: Path): Outcome<Regex> {
            if (Files.notExists(rulesFile, NOFOLLOW_LINKS)) return Outcome.Ok(defaultPattern)
            return TomlSource.read(rulesFile).flatMap { rules ->
                if (KEY !in rules.keys) return@flatMap Outcome.Ok(defaultPattern)
                val ref = SourceRef(rulesFile.fileName.toString(), rules.line(KEY))
                val pattern = rules.string(KEY)
                if (pattern.isNullOrBlank()) {
                    val problem =
                        Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, "Expected a pin pattern", ref)
                    return@flatMap Outcome.Err(listOf(problem))
                }
                try {
                    Outcome.Ok(Regex(pattern))
                } catch (invalid: PatternSyntaxException) {
                    val issue = Problem(ProblemCode.SEMANTIC_PATTERN_INVALID, Severity.ERROR, invalid.description, ref)
                    Outcome.Err(listOf(issue))
                }
            }
        }

        public fun build(
            episodes: List<EpisodeAst>,
            contexts: Map<SourceRef, Context>,
            pattern: Regex = defaultPattern,
        ): PinRegistry {
            val collector = PinCollector(pattern)
            for (episode in episodes.sortedBy { it.number }) {
                for (item in episode.items) {
                    if (item is Item.Pin) collector.define(item, episode.number, contexts[item.ref] ?: Context.InScene)
                    if (item is Item.Choice) item.options.forEach(collector::check)
                }
            }
            return collector.summary()
        }
    }
}

private class PinCollector(
    private val pattern: Regex,
) {
    private val pins = mutableMapOf<PinId, PinRecord>()
    private val right = mutableSetOf<PinId>()
    private val problems = mutableListOf<Problem>()

    fun summary(): PinRegistry = PinRegistry(pins.toMap(), pins.keys - right, problems.toList())

    fun define(
        pin: Item.Pin,
        episode: Int,
        context: Context,
    ) {
        val existing = pins.putIfAbsent(pin.id, PinRecord(pin, episode, context))
        if (existing != null) {
            problems.add(
                Problem(
                    ProblemCode.SEMANTIC_PIN_DUPLICATE,
                    Severity.ERROR,
                    "Pin ${pin.id} already appears in episode ${existing.episode} at line ${existing.pin.ref.line}.",
                    pin.ref,
                ),
            )
        }
    }

    fun check(option: Option) {
        val references = option.pins.toMutableSet()
        for (text in listOf(option.label, option.outcome)) {
            pattern.findAll(text).mapTo(references) { PinId(it.value) }
        }
        for (id in references) {
            if (id !in pins) {
                problems.add(
                    Problem(
                        ProblemCode.SEMANTIC_PIN_UNDEFINED,
                        Severity.ERROR,
                        "Define pin $id before this option.",
                        option.ref,
                    ),
                )
            }
        }
        if (option.result == OptionResult.RIGHT) right.addAll(option.pins)
    }
}
