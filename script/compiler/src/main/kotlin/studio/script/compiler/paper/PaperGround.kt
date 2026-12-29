package studio.script.compiler.paper

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.invalid
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PaperSheet
import studio.script.model.story.TypeHabits

/**
 * `same(a, b, n)` and `apart(a, b, n)`: the writer names the two papers of the question, in any order, and how many places
 * the player owes. The sheets say which places those are. They always lie on the paper the question calls the later one.
 */
internal fun BindingBlock.paperGround(
    head: String,
    argument: String,
    sheets: Map<AssetId, PaperSheet>,
): Outcome<Target.Against> {
    val words = argument.split(',').map(String::trim)
    val papers = listOf("earlier", "later").mapNotNull { key -> this[key]?.takeIf { AssetId(it) in sheets } }
    val owed = words.last().toIntOrNull()
    if (owed == null || papers.distinct().size != PAIR || words.dropLast(ONE).sorted() != papers.sorted()) {
        val told = "$head($argument) needs the earlier and the later paper of its question, then a number"
        return Outcome.Err(listOf(invalid(ref, told, ProblemCode.BIND_PAPER_UNKNOWN)))
    }
    val (earlier, later) = papers.map(::AssetId)
    val places = places(head == SAME, sheets.getValue(earlier), sheets.getValue(later))
    val ordinary = places.filterValues { it }.keys
    val told =
        when {
            owed < FEWEST -> "fewer than $FEWEST places prove nothing"
            owed > places.size -> "the sheets give only ${places.size} such places, ${places.keys}"
            owed <= ordinary.size -> "any machine would do, $ordinary are ordinary habits"
            else -> return Outcome.Ok(Target.Against(ClaimId(head), SetOf(places.keys.hotspots(later), owed)))
        }
    return Outcome.Err(listOf(invalid(ref, "$head($argument): $told", ProblemCode.STORY_PAPER_NO_GROUND)))
}

private fun Set<String>.hotspots(paper: AssetId): Set<Target> = map { Target.Hotspot(paper, it) }.toSet()

/** The places that agree, or that differ, and whether two machines would share them by chance. */
private fun places(
    same: Boolean,
    earlier: PaperSheet,
    later: PaperSheet,
): Map<String, Boolean> =
    earlier.shared(later).filterValues { it == same }.mapValues { (id, _) ->
        same && id in ORDINARY && later.machine?.traits()?.get(id) == ORDINARY[id]
    }

private const val SAME = "same"
private const val PAIR = 2
private const val ONE = 1
private const val FEWEST = 2
private val ORDINARY = TypeHabits().traits()
