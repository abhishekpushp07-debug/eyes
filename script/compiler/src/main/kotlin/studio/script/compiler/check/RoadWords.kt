package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op

/** Says a road and a place so that the writer finds them: by his own condition, his line and his words. */
internal class RoadWords(
    private val episodes: List<LoweredEpisode>,
) {
    fun place(place: Fact.Passed): String = "e${place.episode} line ${line(place)}"

    /** The turns that lead there, empty when no turn is needed. */
    fun example(road: Road): String =
        if (road.turns.isEmpty()) "" else " For example: ${road.turns.joinToString(", then ", transform = ::turn)}"

    private fun turn(turn: Turn): String {
        val pack = episode(turn.episode).pack
        val place = place(Fact.Passed(turn.episode, turn.op))
        val done =
            when (val op = pack.ops[turn.op]) {
                is Op.Ask -> {
                    val options = pack.interactions[op.interaction].options
                    turn.option?.let { options[it].label } ?: "left open"
                }

                is Op.Grant -> {
                    if (turn.option == null) "${op.pin} left lying" else "${op.pin} picked up"
                }

                else -> {
                    "passed"
                }
            }
        return "$place > $done"
    }

    private fun line(place: Fact.Passed): Int = episode(place.episode).sources.refs[place.op].line

    private fun episode(number: Int): LoweredEpisode = episodes.first { it.pack.header.episode == number }
}

/** What of this branch does not hold on the road, as the writer would write it: `KEPT` fails on the road `-KEPT`. */
internal fun FlagExpr.failing(road: Road): List<FlagExpr.Term> =
    terms.filter { (Fact.Flagged(it.flag) in road.facts) == it.negated }.map { it.copy(negated = !it.negated) }

/** The operation that shows the line at [ref], once its place has been entered. */
internal fun LoweredEpisode.place(ref: SourceRef): Fact.Passed? =
    sources.refs.indices
        .lastOrNull { sources.refs[it] == ref && pack.ops[it] !is Op.Enter }
        ?.let { Fact.Passed(pack.header.episode, it) }
