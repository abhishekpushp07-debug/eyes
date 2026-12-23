package studio.script.compiler.check

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.resolve.SeasonTree

/** Stable keys carry no dialogue, even for failed rules. */
public data class RuleResult(
    val id: String,
    val episode: Int?,
    val passed: Boolean,
    val severity: Severity = Severity.ERROR,
    val detail: String? = null,
)

public class StoryRule(
    public val id: String,
    public val severity: Severity,
    private val evaluate: (SeasonTree) -> List<RuleResult>,
) {
    public fun run(tree: SeasonTree): List<RuleResult> = evaluate(tree)
}

internal fun EpisodeAst.proofs(keywords: Set<String>): List<Item.Choice> =
    items.filterIsInstance<Item.Choice>().filter { choice ->
        choice.options.any { it.kind == OptionKind.PIN } || keywords.any { choice.prompt.startsWith(it) }
    }

public object StructureChecks {
    private const val MIN_HOOK = 8
    private const val MIN_OPTIONS = 2
    private val whitespace = Regex("\\s+")

    public fun check(
        tree: SeasonTree,
        proofKeywords: Set<String> = emptySet(),
    ): List<RuleResult> = rules(proofKeywords).flatMap { it.run(tree) }

    public fun rules(proofKeywords: Set<String>): List<StoryRule> =
        listOf(
            once("parsed") { tree -> tree.episodes.all { it.ast != null } },
            once("numbering") { tree ->
                tree.episodes.map { it.number } == tree.episodes.indices.map { it.inc() } &&
                    tree.episodes.all { it.entry.number == it.number }
            },
            each("hook", Severity.WARNING) { episode, _ ->
                episode.logline
                    .trim()
                    .split(whitespace)
                    .size >= MIN_HOOK
            },
            each("ending") { episode, _ -> episode.items.lastOrNull() is Item.Notif },
            each("proof-options") { episode, _ ->
                episode.proofs(proofKeywords).all { it.options.size >= MIN_OPTIONS }
            },
            StoryRule("pin-once", Severity.ERROR, ::uniquePins),
            each("pin-available") { episode, tree -> !episode.has(tree, ProblemCode.SEMANTIC_PIN_UNDEFINED) },
            each("clock") { episode, tree -> !episode.has(tree, ProblemCode.SEMANTIC_CLOCK_BACK) },
            once("flags") { tree -> tree.problems.none { it.code == ProblemCode.SEMANTIC_FLAG_NEVER_SET } },
        )

    private fun once(
        id: String,
        test: (SeasonTree) -> Boolean,
    ): StoryRule = StoryRule(id, Severity.ERROR) { listOf(RuleResult(id, null, test(it))) }

    private fun each(
        id: String,
        severity: Severity = Severity.ERROR,
        test: (EpisodeAst, SeasonTree) -> Boolean,
    ): StoryRule =
        StoryRule(id, severity) { tree ->
            tree.episodes.mapNotNull { it.ast }.map { RuleResult(id, it.number, test(it, tree), severity) }
        }

    private fun EpisodeAst.has(
        tree: SeasonTree,
        code: ProblemCode,
    ): Boolean {
        val file = items.firstOrNull()?.ref?.file ?: return false
        return tree.problems.any { it.code == code && it.ref?.file == file }
    }

    private fun uniquePins(tree: SeasonTree): List<RuleResult> {
        val seen = mutableSetOf<String>()
        return tree.episodes.mapNotNull { it.ast }.flatMap { episode ->
            episode.items.filterIsInstance<Item.Pin>().map { pin ->
                RuleResult("pin-once.${pin.id.value}", episode.number, seen.add(pin.id.value))
            }
        }
    }
}
