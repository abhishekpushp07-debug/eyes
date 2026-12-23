package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.Compiler
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.readLines
import studio.script.compiler.report.Coverage
import studio.script.compiler.report.Stats
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.TitleManifest
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** Authoring input is kept outside the pack and outside the result graph. */
public fun authorScripts(
    source: TitleSource,
    tree: SeasonTree,
): Map<Int, String> {
    val lookup = source.scripts.associateBy { source.titleDir.relativize(it).invariantSeparatorsPathString }
    return tree.episodes
        .mapNotNull { entry ->
            val path = lookup["seasons/${tree.season.id}/${entry.entry.file}"] ?: return@mapNotNull null
            val input = Compiler.load(source, path).flatMap(::readLines).getOrNull() ?: return@mapNotNull null
            entry.number to input.lines.joinToString("\n")
        }.toMap()
}

public class TitleRules private constructor(
    private val rules: List<Requirement>,
    private val keywords: Set<String>,
) {
    public fun check(
        tree: SeasonTree,
        manifest: TitleManifest,
        raw: Map<Int, String>,
    ): List<RuleResult> {
        val episodes = tree.episodes.mapNotNull { it.ast }
        val facts = Summaries(episodes, manifest)
        return rules.flatMap { rule ->
            when (rule.type) {
                "min-coverage" -> {
                    listOf(rule.coverage(tree))
                }

                "min-average" -> {
                    listOf(
                        RuleResult(
                            "min-average",
                            null,
                            facts.tools >= rule.minimum * episodes.size.toLong(),
                        ),
                    )
                }

                "count-cards" -> {
                    facts.cardsAfter(rule)
                }

                else -> {
                    episodes.map { episode -> test(rule, episode, raw[episode.number].orEmpty()) }
                }
            }
        }
    }

    private fun test(
        rule: Requirement,
        episode: EpisodeAst,
        text: String,
    ): RuleResult {
        val valid =
            when (rule.type) {
                "require-message" -> {
                    episode.items.filterIsInstance<Item.Message>().any {
                        it.who == rule.word("speaker") && it.time == rule.word("time")
                    }
                }

                "require-text" -> {
                    rule.word("literal") in text
                }

                "min-per-episode" -> {
                    count(rule.word("metric"), episode) >= rule.minimum
                }

                else -> {
                    false
                }
            }
        val id = if (rule.type == "min-per-episode") "${rule.type}.${rule.word("metric")}" else rule.type
        return RuleResult(id, episode.number, valid || episode.number in rule.except)
    }

    private fun count(
        metric: String,
        episode: EpisodeAst,
    ): Int =
        when (metric) {
            "proof" -> {
                episode.proofs(keywords).size
            }

            "ledger" -> {
                episode.items.indices.count { i ->
                    episode.items[i] is Item.LedgerLine && episode.items.getOrNull(i.dec()) !is Item.LedgerLine
                }
            }

            else -> {
                error("Unsupported story metric")
            }
        }

    public companion object {
        public fun read(file: Path): Outcome<TitleRules> {
            if (Files.notExists(file, NOFOLLOW_LINKS)) return Outcome.Ok(TitleRules(emptyList(), emptySet()))
            return Stats.proofKeywords(file).flatMap { keywords ->
                TomlSource.read(file).flatMap { source -> decode(source, keywords) }
            }
        }

        private fun decode(
            source: TomlSource,
            keywords: Set<String>,
        ): Outcome<TitleRules> =
            try {
                val values = source.data["rules"] ?: JsonArray(emptyList())
                val rules = (values as JsonArray).map { Requirement(it as JsonObject) }
                Outcome.Ok(TitleRules(rules, keywords))
            } catch (_: IllegalArgumentException) {
                invalid(source)
            } catch (_: ClassCastException) {
                invalid(source)
            }

        private fun invalid(source: TomlSource): Outcome.Err {
            val location = SourceRef("rules.toml", source.line("rules"))
            return Outcome.Err(
                listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, "Invalid title rule", location)),
            )
        }
    }
}

private class Requirement(
    private val values: JsonObject,
) {
    val type = word("type")
    val except = (values["except"] as? JsonArray).orEmpty().map { requireNotNull((it as? JsonPrimitive)?.intOrNull) }
    val minimum = if (type.startsWith("min-")) number("minimum") else ZERO

    init {
        require("except" !in values || values["except"] is JsonArray)
        when (type) {
            "require-message" -> {
                word("speaker")
                word("time")
            }

            "require-text" -> {
                word("literal")
            }

            "min-coverage" -> {
                require(number("episode") > ZERO && minimum <= FULL)
                require(word("metric") in setOf("choices", "targets", "pins", "assets"))
            }

            "min-per-episode" -> {
                require(word("metric") in setOf("proof", "ledger"))
            }

            "min-average" -> {
                require(word("metric") == "tool")
            }

            "count-cards" -> {
                number("after")
                number("count")
            }

            else -> {
                throw IllegalArgumentException("Unknown rule type")
            }
        }
    }

    fun word(key: String): String =
        requireNotNull((values[key] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content)

    fun number(key: String): Int = requireNotNull((values[key] as? JsonPrimitive)?.intOrNull?.takeIf { it >= ZERO })

    private companion object {
        const val ZERO = 0
        const val FULL = 100
    }
}

private fun Requirement.coverage(tree: SeasonTree): RuleResult {
    val episode = number("episode")
    val metric = word("metric")
    val row = Coverage.measure(tree).find { it.episode == episode }
    val measured =
        when (metric) {
            "choices" -> row?.choices
            "targets" -> row?.targets
            "pins" -> row?.pins
            else -> row?.assets
        }
    return RuleResult("min-coverage.$metric", episode, measured != null && measured >= minimum)
}

private class Summaries(
    private val episodes: List<EpisodeAst>,
    manifest: TitleManifest,
) {
    private val items = episodes.flatMap { it.items }
    val tools =
        items.filterIsInstance<Item.Choice>().count { choice ->
            manifest.vocab.tools.keys
                .any { it in choice.prompt }
        }
    private val patterns = manifest.cardSeries.map { Regex(it.pattern) }
    private val cards = items.filterIsInstance<Item.Event>().count { event -> patterns.any { it.matches(event.text) } }

    fun cardsAfter(rule: Requirement): List<RuleResult> =
        if (episodes.size == rule.number("after")) {
            listOf(RuleResult("count-cards", null, cards == rule.number("count")))
        } else {
            emptyList()
        }
}
