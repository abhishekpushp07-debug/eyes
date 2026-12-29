package studio.surfaces.bench

import studio.engine.bench.Mix
import studio.script.model.story.LayerKind
import kotlin.math.roundToInt

/** What the player's hands have set on one recording. Only these hands change it: a wrong answer leaves all of it alone. */
internal data class Hands(
    val voice: Float = FULL,
    val room: Float = FULL,
    val behind: Float = FULL,
    private val former: Map<LayerKind, Float> = emptyMap(),
) {
    fun level(kind: LayerKind): Float =
        when (kind) {
            LayerKind.VOICE -> voice
            LayerKind.ROOM -> room
            LayerKind.BEHIND -> behind
        }

    /** [from] is the level at which this pull began. A fader that ends on the ground can be brought back to there. */
    fun moved(
        kind: LayerKind,
        level: Float,
        from: Float = level(kind),
    ): Hands {
        val back = if (level == NONE && from >= HEARD) former + (kind to from) else former
        return when (kind) {
            LayerKind.VOICE -> copy(voice = level, former = back)
            LayerKind.ROOM -> copy(room = level, former = back)
            LayerKind.BEHIND -> copy(behind = level, former = back)
        }
    }

    /** The reader and the keys move in tens and land on whole tens. */
    fun stepped(
        kind: LayerKind,
        level: Float,
    ): Hands = moved(kind, (level / STEP).roundToInt().coerceIn(FIRST, STEPS) * STEP)

    fun toggled(kind: LayerKind): Hands = moved(kind, if (level(kind) > NONE) NONE else former[kind] ?: FULL)

    /** The same for the ear, with the head turned by [turn]. */
    fun mix(turn: Int = FIRST): Mix = Mix(voice.roundToInt(), room.roundToInt(), behind.roundToInt(), turn)

    /** How much of its own light a layer has. */
    fun ink(kind: LayerKind): Float = level(kind) / FULL

    /**
     * How thick the voice lies over what is behind it. It lifts faster than the voice's own picture fades, as the ear is free
     * long before the voice is gone: at half the voice a fifth is left.
     */
    fun fog(): Float = COVER * ink(LayerKind.VOICE) * ink(LayerKind.VOICE)

    companion object {
        const val FULL: Float = 100f
        const val NONE: Float = 0f
        const val STEPS: Int = 10
        private const val STEP = 10f
        private const val COVER = 0.84f

        /** Below this nobody hears a layer. Nobody means such a level when he asks to have it back. */
        private const val HEARD = 20f
    }
}

/**
 * One pull on a fader. It begins wherever the thumb lies and nothing jumps under it. Both ends are always within reach:
 * the level is at an end when the finger is at that end of the fader. Only the last place of the finger counts.
 */
internal class FaderPull(
    private val from: Float,
    private val startPx: Float,
    widthPx: Float,
    leastPx: Float,
) {
    private val leftPx = maxOf(startPx, leastPx)
    private val rightPx = maxOf(widthPx - startPx, leastPx)

    fun at(px: Float): Float {
        val way = px - startPx
        val level = if (way < ORIGIN) from + from * way / leftPx else from + (Hands.FULL - from) * way / rightPx
        return when {
            level < NEAR -> Hands.NONE
            level > Hands.FULL - NEAR -> Hands.FULL
            else -> level
        }
    }

    private companion object {
        /** A thumb that is this near to an end means the end. */
        const val NEAR = 2f
    }
}
