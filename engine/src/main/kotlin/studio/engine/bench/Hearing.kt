package studio.engine.bench

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide

/** What an ear catches of a sound: the sound itself, something without a name, or nothing. */
public enum class Clarity { CLEAR, SMUDGE, SILENT }

/** The faders from 0 to 100 and the turn of the head from -100, left, to 100, right. As it opens it is the plain note. */
public data class Mix(
    val voice: Int = FULL,
    val room: Int = FULL,
    val behind: Int = FULL,
    val turn: Int = AHEAD,
) {
    public fun level(kind: LayerKind): Int =
        when (kind) {
            LayerKind.VOICE -> voice
            LayerKind.ROOM -> room
            LayerKind.BEHIND -> behind
        }.coerceIn(NOTHING, FULL)

    public fun with(
        kind: LayerKind,
        level: Int,
    ): Mix =
        when (kind) {
            LayerKind.VOICE -> copy(voice = level)
            LayerKind.ROOM -> copy(room = level)
            LayerKind.BEHIND -> copy(behind = level)
        }

    /** What the turned head leaves of a side, in hundredths. The near side and the middle stay whole. */
    public fun share(side: SoundSide): Int =
        when (side) {
            SoundSide.LEFT -> FULL - turn
            SoundSide.MIDDLE -> FULL
            SoundSide.RIGHT -> FULL + turn
        }.coerceIn(NOTHING, FULL)

    private companion object {
        const val NOTHING = 0
        const val AHEAD = 0
        const val FULL = 100
    }
}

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
    var until: Long? = null
    for (over in marks) {
        val end = over.toMs + EDGE_MS
        if (atMs < over.fromMs - EDGE_MS || atMs >= end || layer(over)?.kind != LayerKind.VOICE) continue
        val voice = heard(over, mix)
        if (voice >= AUDIBLE && voice * TWICE > heard) until = maxOf(end, until ?: end)
    }
    return until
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
