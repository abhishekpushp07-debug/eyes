package studio.script.model.story

import studio.script.model.story.FieldRun.Event
import studio.script.model.story.FieldRun.Step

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
