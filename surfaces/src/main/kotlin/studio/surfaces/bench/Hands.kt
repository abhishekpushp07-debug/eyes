package studio.surfaces.bench

import studio.engine.bench.Bench.Mix
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundSide
import kotlin.math.abs
import kotlin.math.roundToInt

/** What the player's hands have set on one recording. Only these hands change it: a wrong answer leaves all of it alone. */
@Suppress("LongParameterList") // Three faders, a head, and what each of them comes back to.
internal data class Hands(
    val voice: Float = FULL,
    val room: Float = FULL,
    val behind: Float = FULL,
    val turn: Int = FIRST,
    private val former: Map<LayerKind, Float> = emptyMap(),
    private val lean: Float = NONE,
) {
    fun level(kind: LayerKind): Float =
        when (kind) {
            LayerKind.VOICE -> voice - lean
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
        val held = copy(former = back, lean = NONE)
        return when (kind) {
            LayerKind.VOICE -> held.copy(voice = level)
            LayerKind.ROOM -> held.copy(room = level)
            LayerKind.BEHIND -> held.copy(behind = level)
        }
    }

    /** The voice stands so much lower without a hand on it: picture, words and ear go with it, and the next hand ends it. */
    fun leaning(by: Float): Hands = copy(lean = by)

    /** The reader and the keys move in tens and land on whole tens. */
    fun stepped(
        kind: LayerKind,
        level: Float,
    ): Hands = moved(kind, (level / STEP).roundToInt().coerceIn(FIRST, STEPS) * STEP)

    /** Down and back to where a hand had left it, also while the voice leans by itself. */
    fun toggled(kind: LayerKind): Hands =
        with(leaning(NONE)) { moved(kind, if (level(kind) > NONE) NONE else former[kind] ?: FULL) }

    /** A hand has left something otherwise than the recording was sent. */
    val changed: Boolean get() = voice < FULL || room < FULL || behind < FULL || turn != FIRST

    /** The same for the ear. */
    fun mix(): Mix = Mix(level(LayerKind.VOICE).roundToInt(), room.roundToInt(), behind.roundToInt(), turn)

    /** The head from -100, left, to 100, right. Ahead and all the way round are easy to find by hand. */
    fun turned(to: Float): Hands {
        val whole = FULL.toInt()
        return copy(
            lean = NONE,
            turn =
                when {
                    abs(to) < STOP -> FIRST
                    to < STOP - whole -> -whole
                    to > whole - STOP -> whole
                    else -> to.roundToInt()
                },
        )
    }

    /** The reader turns it by halves. */
    fun stepTo(turn: Float): Float = (turn / HALFWAY).roundToInt().coerceIn(-TURNS, TURNS) * HALFWAY.toFloat()

    /** Turned less than half it still listens to both. */
    val looks: SoundSide
        get() =
            when {
                turn <= -HALFWAY -> SoundSide.LEFT
                turn >= HALFWAY -> SoundSide.RIGHT
                else -> SoundSide.MIDDLE
            }

    /** What the turned head leaves of the nearest of these [sides], as in the rule of hearing. */
    fun share(sides: List<SoundSide>): Float {
        var most = if (sides.isEmpty()) FULL else NONE
        for (index in sides.indices) {
            val away =
                when (sides[index]) {
                    SoundSide.LEFT -> turn
                    SoundSide.MIDDLE -> FIRST
                    SoundSide.RIGHT -> -turn
                }
            most = maxOf(most, FULL - maxOf(away, FIRST))
        }
        return most / FULL
    }

    /** How much of its own light a layer has, and in a slice of the recording. */
    fun ink(kind: LayerKind): Float = level(kind) / FULL

    fun ink(
        kind: LayerKind,
        slice: Slice,
    ): Float = ink(kind) * share(slice.sides(kind))

    /**
     * How thick the voice lies over a layer. It is the rule of hearing drawn: only what is heard of the voice against what is
     * heard of that layer counts, and where the voice is half as high the ear is free and a fifth of the fog is left.
     */
    fun fog(
        over: LayerKind,
        slice: Slice? = null,
    ): Float {
        val loud = level(LayerKind.VOICE).roundToInt() * (slice?.cover?.let(::share) ?: WHOLE)
        if (loud < HEARD || slice?.cover?.isEmpty() == true) return NONE
        val share = (loud / (level(over) * (slice?.sides(over)?.let(::share) ?: WHOLE))).coerceAtMost(WHOLE)
        return COVER * share * share
    }

    /** What the fog over [under] needs beyond the one that will lie over [front] and it together. */
    fun fogBeyond(
        under: LayerKind,
        front: LayerKind,
        slice: Slice? = null,
    ): Float = (WHOLE - (WHOLE - fog(under, slice)) / (WHOLE - fog(front, slice))).coerceAtLeast(NONE)

    /** The louder of what lies behind the voice stands in front of the other. */
    fun front(): LayerKind = if (behind > room) LayerKind.BEHIND else LayerKind.ROOM

    companion object {
        const val FULL: Float = 100f
        const val NONE: Float = 0f
        const val STEPS: Int = 10
        const val HALFWAY: Int = 50
        private const val TURNS = 2
        private const val STEP = 10f
        private const val COVER = 0.84f
        private const val STOP = 10f

        /** Below this nobody hears a layer. Nobody who asks to have it back means such a level. */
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
