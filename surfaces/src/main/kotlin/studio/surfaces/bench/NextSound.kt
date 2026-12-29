package studio.surfaces.bench

import studio.engine.bench.Bench.Mix
import studio.engine.bench.clearFrom
import studio.script.model.story.SoundBench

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
