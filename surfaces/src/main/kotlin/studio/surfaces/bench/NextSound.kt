package studio.surfaces.bench

import studio.engine.bench.Bench.Mix
import studio.engine.bench.clearFrom
import studio.script.model.story.SoundBench
import kotlin.math.abs

/**
 * The next thing that can be heard with the faders as they are, and after the last one the first again. Nothing here counts
 * what is hidden or leads to it: whoever walks from sound to sound learns no more than an ear.
 */
internal fun SoundBench.nextHeard(
    atMs: Long,
    mix: Mix,
): Long? {
    val heard = marks.filter { layer(it) != null }.mapNotNull { clearFrom(it, mix) }.sorted()
    return heard.firstOrNull { it > atMs } ?: heard.firstOrNull()
}

/**
 * Where a swipe of the reader from [here] to [there] stops: where the words change first, or else [there]. In whole seconds a
 * short sound would never be said. What is hidden stops nobody, for only what the page shows anyway counts. Whoever asks for a
 * place far away by its number gets that place.
 */
internal fun SoundBench.stop(
    here: Long,
    there: Long,
    mix: Mix,
): Long {
    if (abs(there - here) > SWIPE_MS) return there
    val now = page(here, mix)
    val edges = marks.flatMap { listOf(it.fromMs, it.toMs, it.fromMs - FREE_MS, it.toMs + FREE_MS) }.sorted()
    val way =
        if (there > here) {
            edges.filter { it in here + NEXT..there }
        } else {
            edges.map { it - NEXT }.filter { it in there..<here }.asReversed()
        }
    return way.firstOrNull { page(it, mix) != now } ?: there
}

/** A swipe is a second long, and a little longer where the recording does not end on a whole one. */
internal const val SWIPE_MS = 1_500L
