package studio.engine.field

import studio.engine.field.FieldRun.Event
import studio.engine.field.FieldRun.Step
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order

/** One move a corner, in the order of the walk. Only lost sight ends it early: moves after that change nothing. */
internal fun FieldBrief.Follow.play(
    truth: FieldTruth.Follow,
    order: Order,
): FieldRun? {
    if (!knows(order)) return null
    val steps = mutableListOf<Step>()

    fun times(event: Event) = steps.count { it.event == event }
    for ((index, turn) in truth.corners.withIndex()) {
        val move = order.moves.getOrNull(index) ?: return null
        val event = turn.after(move.what)
        steps += Step(index, event, turn.eyes.takeIf { event == Event.NOTICED }, move.at)
        if (event == Event.NOTICED && times(event) == FIRST) steps += Step(index, Event.LOOKED, null, move.at)
        if (event == Event.LOST && times(event) >= truth.sight) return FieldRun(Degree.LOST, steps)
    }
    return FieldRun(if (times(Event.NOTICED) >= truth.patience) Degree.COSTLY else Degree.CLEAN, steps)
}

private fun FieldBrief.Follow.knows(order: Order): Boolean =
    order.moves.size <= corners.size &&
        order.moves.zip(corners).all { (move, corner) -> move.at == corner.at && move.what in corner.steps() }

private fun FieldBrief.Corner.steps(): List<String> =
    ways.keys.flatMap { listOf(FieldBrief.step(it, near = true), FieldBrief.step(it, near = false)) }

/** The right way is safe near in a crowd and far in an empty street. */
private fun FieldTruth.Turn.after(step: String): Event =
    when (step) {
        FieldBrief.step(way, near = crowded) -> Event.SEEN
        FieldBrief.step(way, near = true) -> Event.NOTICED
        else -> Event.LOST
    }

private const val FIRST = 1
