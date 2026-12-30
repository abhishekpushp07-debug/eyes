package studio.surfaces.bench

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundSide

/**
 * A piece of the recording in which nothing changes. [cover] are the sides from which a voice lies over the rest: a word covers
 * a moment longer than it lasts, so a pause too short for the ear is none, and in a longer one there is no cover. Between words
 * the picture of the voice keeps the side of whoever is nearer, so that the end of a word goes with its word.
 */
internal class Slice(
    val fromMs: Long,
    val toMs: Long,
    val cover: List<SoundSide>,
    private val sides: Map<LayerKind, List<SoundSide>>,
) {
    fun sides(kind: LayerKind): List<SoundSide> = sides[kind].orEmpty()
}

internal fun SoundBench.slices(): List<Slice> {
    val voices = stretches().sortedBy { it.fromMs }
    val rests =
        voices.mapNotNull { next ->
            val end = voices.filter { it.fromMs < next.fromMs }.maxOfOrNull { it.toMs }
            if (end == null || end >= next.fromMs) null else end + (next.fromMs - end) / HALVES
        }
    val near = voices.flatMap { listOf(it.fromMs - FREE_MS, it.fromMs, it.toMs, it.toMs + FREE_MS) }
    val edges = marks.flatMap { listOf(it.fromMs, it.toMs) } + near + rests
    return (edges.map { it.coerceIn(START, lengthMs) } + START + lengthMs)
        .distinct()
        .sorted()
        .zipWithNext { from, to -> slice(voices, from, to) }
}

private fun SoundBench.slice(
    voices: List<Stretch>,
    fromMs: Long,
    toMs: Long,
): Slice {
    val here = marks.filter { it.fromMs <= fromMs && it.toMs >= toMs }.groupBy { layer(it)?.kind }

    fun around(kind: LayerKind) = here[kind].orEmpty().map(::side).distinct()
    return Slice(
        fromMs,
        toMs,
        voices.covering(fromMs, toMs).sides(),
        mapOf(
            LayerKind.VOICE to voices.nearest(fromMs, toMs).sides(),
            LayerKind.ROOM to around(LayerKind.ROOM),
            LayerKind.BEHIND to around(LayerKind.BEHIND),
        ),
    )
}

private fun List<Stretch>.sides() = map { it.side }.distinct()

private fun List<Stretch>.speaking(
    fromMs: Long,
    toMs: Long,
) = filter { it.fromMs <= fromMs && it.toMs >= toMs }

private fun List<Stretch>.covering(
    fromMs: Long,
    toMs: Long,
): List<Stretch> {
    val end = filter { it.toMs <= fromMs }.maxOfOrNull { it.toMs }
    val next = firstOrNull { it.fromMs >= toMs }?.fromMs
    val pause = if (end == null || next == null) Long.MAX_VALUE else next - end
    if (speaking(fromMs, toMs).isEmpty() && pause >= FREE_MS + FREE_MS) return emptyList()
    return filter { it.fromMs - FREE_MS <= fromMs && it.toMs + FREE_MS >= toMs }
}

/** Who speaks, or in a pause the one who spoke last or speaks next. */
private fun List<Stretch>.nearest(
    fromMs: Long,
    toMs: Long,
): List<Stretch> =
    speaking(fromMs, toMs).ifEmpty {
        listOfNotNull(minByOrNull { if (it.toMs <= fromMs) fromMs - it.toMs else it.fromMs - toMs })
    }

private const val HALVES = 2
