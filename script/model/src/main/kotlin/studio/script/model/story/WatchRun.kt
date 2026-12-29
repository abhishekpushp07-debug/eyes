package studio.script.model.story

import studio.script.model.ir.Moment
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
    val steps = frames.sorted().map { Step(it, Event.KEPT, null, clip.value) }
    return FieldRun(frames.minOfOrNull(truth::degree) ?: Degree.LOST, steps)
}

/** The picture he takes with him: the best on the roll, and of equal ones the first. Null where he kept none. */
public fun FieldScene.bestPicture(order: Order): Moment? {
    val truth = truth as? FieldTruth.Watch ?: return null
    val clip = (brief as? FieldBrief.Watch)?.clip ?: return null
    return order.moves.mapNotNull { it.what.toIntOrNull() }.minByOrNull(truth::degree)?.let { Moment(clip, it) }
}

private fun FieldTruth.Watch.degree(frame: Int): Degree =
    windows.filter { frame in it.from..it.to }.minOfOrNull { it.degree } ?: Degree.LOST

/**
 * When each sight comes to whoever watches the stills, by its frame and in milliseconds. The first is there from the
 * beginning. The next one waits until this one has stood for four seconds, for a hand needs them.
 */
public fun List<FieldBrief.Sight>.opensMs(fps: Int): Map<Int, Long> =
    buildMap {
        var free = FIRST_MS
        for (sight in this@opensMs.sortedBy { it.frame }) {
            val at = if (isEmpty()) FIRST_MS else maxOf(free, (sight.frame * SECOND_MS + fps - ONE) / fps)
            put(sight.frame, at)
            free = at + LEAST_MS
        }
    }

private const val START = 0
private const val ONE = 1
private const val FIRST_MS = 0L
private const val SECOND_MS = 1_000L
private const val LEAST_MS = 4_000L
