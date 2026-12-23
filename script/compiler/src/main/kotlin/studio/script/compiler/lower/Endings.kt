package studio.script.compiler.lower

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds

/** Check numbering in season order. Report each finding only when lowering its source episode. */
public object Endings {
    private const val FIRST = 1

    internal fun check(
        ast: EpisodeAst,
        season: SeasonTree,
        grammar: EventGrammar,
        name: String,
    ): List<Problem> {
        val file =
            ast.items
                .firstOrNull()
                ?.ref
                ?.file ?: "seasons/" + season.season.id + "/" + name
        val episodes = season.episodes.mapNotNull { it.ast }
        return cards(episodes, grammar).filter { it.ref?.file == file } + ending(ast, file)
    }

    public fun ending(
        ast: EpisodeAst,
        file: String,
    ): List<Problem> {
        val last = ast.items.lastOrNull()
        if (last is Item.Notif) return emptyList()
        val ref = last?.ref ?: SourceRef(file, FIRST)
        return listOf(
            Problem(
                ProblemCode.SEMANTIC_EPISODE_NO_ENDING,
                Severity.ERROR,
                "End the episode with a notification",
                ref,
            ),
        )
    }

    public fun cards(
        episodes: List<EpisodeAst>,
        grammar: EventGrammar,
    ): List<Problem> {
        val seen = mutableMapOf<String, MutableSet<Int>>()
        val events = episodes.sortedBy { it.number }.flatMap { it.items.filterIsInstance<Item.Event>() }
        return events.mapNotNull { item ->
            val event = grammar.classify(item.text)
            if (event.kind != EventKinds.CARD) return@mapNotNull null
            val series = event.fields["series"] ?: return@mapNotNull null
            val number = event.fields["n"]?.toIntOrNull()
            checkNumber(seen.getOrPut(series) { mutableSetOf() }, number, item.ref)
        }
    }

    private fun checkNumber(
        seen: MutableSet<Int>,
        number: Int?,
        ref: SourceRef,
    ): Problem? {
        val next = seen.maxOrNull()?.inc() ?: FIRST
        return when {
            number == null || number < FIRST -> {
                Problem(
                    ProblemCode.SEMANTIC_CARD_GAP,
                    Severity.ERROR,
                    "Card numbers must be positive integers",
                    ref,
                )
            }

            !seen.add(number) -> {
                Problem(
                    ProblemCode.SEMANTIC_CARD_DUPLICATE,
                    Severity.ERROR,
                    "This card number is already in the series",
                    ref,
                )
            }

            number != next -> {
                Problem(
                    ProblemCode.SEMANTIC_CARD_GAP,
                    Severity.WARNING,
                    "Expected card $next, found $number",
                    ref,
                )
            }

            else -> {
                null
            }
        }
    }
}
