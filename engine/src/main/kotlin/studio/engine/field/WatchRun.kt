package studio.engine.field

import studio.engine.field.FieldRun.Event
import studio.engine.field.FieldRun.Step
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order

/** The best picture decides. A picture of another clip, or one that names no frame, is no order. */
internal fun FieldBrief.Watch.play(
    truth: FieldTruth.Watch,
    order: Order,
): FieldRun? {
    val frames =
        order.moves
            .filter { it.at == clip.value }
            .mapNotNull { it.what.toIntOrNull() }
            .filter { it >= START }
    if (frames.size < order.moves.size || frames.size > shots) return null
    val shown = truth.windows.filter { window -> frames.any { it in window.from..window.to } }
    val steps = frames.sorted().map { Step(it, Event.KEPT, null, clip.value) }
    return FieldRun(shown.minOfOrNull { it.degree } ?: Degree.LOST, steps)
}

private const val START = 0
