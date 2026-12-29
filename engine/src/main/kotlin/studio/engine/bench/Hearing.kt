package studio.engine.bench

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide

public typealias Clarity = Bench.Clarity

public typealias Mix = Bench.Mix

/** What an ear catches of [mark] in its best moment: a pause of the voice may give it away without any fader. */
public fun SoundBench.clarity(
    mark: SoundMark,
    mix: Mix,
): Clarity = clarity(mark, mix, clearFrom(mark, mix) ?: mark.fromMs)

/**
 * What an ear catches of [mark] at [atMs]. `LayerMix` in :media makes the sound that this rule describes: its gain is the
 * cube of a level, as with the volume keys of the phone, so half a level is 18 dB and a fifth is 42 dB.
 */
public fun SoundBench.clarity(
    mark: SoundMark,
    mix: Mix,
    atMs: Long,
): Clarity =
    when {
        mark.channel == null -> Clarity.CLEAR
        heard(mark, mix) < AUDIBLE -> Clarity.SILENT
        mix.share(side(mark)) < HALF_TURNED || coveredUntil(mark, mix, atMs) != null -> Clarity.SMUDGE
        else -> Clarity.CLEAR
    }

/** The first moment in which [mark] is heard plainly with the faders as they are, or null when there is none. */
public fun SoundBench.clearFrom(
    mark: SoundMark,
    mix: Mix,
): Long? {
    var at = mark.fromMs
    while (at < mark.toMs) {
        if (clarity(mark, mix, at) == Clarity.CLEAR) return at
        at = coveredUntil(mark, mix, at) ?: return null
    }
    return null
}

/**
 * The end of a voice that covers [mark] at [atMs], with the moment an ear needs to come free of it. Others may go on after it.
 * Only the voice hides what lies behind it, and only while it is more than half as high as that sound: in a recording it
 * stands 10 to 20 dB over the rest, and half a level takes 18 dB away. A voice nobody hears hides nothing.
 */
private fun SoundBench.coveredUntil(
    mark: SoundMark,
    mix: Mix,
    atMs: Long,
): Long? {
    if (layer(mark)?.kind == LayerKind.VOICE) return null
    val heard = heard(mark, mix)
    val cover =
        marks.firstOrNull { over ->
            layer(over)?.kind == LayerKind.VOICE &&
                atMs in over.fromMs - EDGE_MS until over.toMs + EDGE_MS &&
                heard(over, mix).let { it >= AUDIBLE && it * TWICE > heard }
        }
    return cover?.let { it.toMs + EDGE_MS }
}

private fun SoundBench.heard(
    mark: SoundMark,
    mix: Mix,
): Int = layer(mark)?.let { mix.level(it.kind) * mix.share(side(mark)) } ?: UNHEARD

private const val UNHEARD = 0
private const val TWICE = 2
private const val HALF_TURNED = 50

/** Level 20 with the head straight, in level times share. */
private const val AUDIBLE = 20 * 100

/** An ear needs a moment to come free of a voice: a gap in it counts as a pause from a quarter of a second on. */
private const val EDGE_MS = 120L
