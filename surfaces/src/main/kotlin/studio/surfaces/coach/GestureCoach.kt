package studio.surfaces.coach

import androidx.compose.runtime.Immutable
import studio.script.model.LexKeys
import java.util.Collections

private const val LEFT = 0.27f
private const val RIGHT = 0.73f
private const val MIDDLE = 0.5f
private const val TOP = 0.17f
private const val BOTTOM = 0.83f

/** A place in a tool, in parts of its width and its height. */
@Immutable
public data class Finger(
    val x: Float,
    val y: Float,
)

/** A movement the coach shows once. [caption] is the lexicon key of the words that replace it under reduced motion. */
@Immutable
public data class Gesture(
    val from: Finger,
    val to: Finger,
    val caption: String,
) {
    internal companion object {
        val DIVIDER = Gesture(Finger(LEFT, MIDDLE), Finger(RIGHT, MIDDLE), LexKeys.GUIDE_DIVIDER)
        val RING = Gesture(Finger(MIDDLE, MIDDLE), Finger(MIDDLE, MIDDLE), LexKeys.GUIDE_RING)
        val CHIP = Gesture(Finger(LEFT, BOTTOM), Finger(RIGHT, MIDDLE), LexKeys.GUIDE_CHIP)
        val SEARCH = Gesture(Finger(LEFT, TOP), Finger(MIDDLE, TOP), LexKeys.GUIDE_SEARCH)
    }
}

/** The tools of Book 1 by kind. A phase of Book 3 names its own in its wiring file. */
internal val firstGestures: Map<String, Gesture> =
    mapOf(
        "compare" to Gesture.DIVIDER,
        "cross" to Gesture.CHIP,
        "search" to Gesture.SEARCH,
        "clock" to Gesture.RING,
    )

@Immutable
internal sealed interface CoachHint {
    data class Caption(
        val text: String,
    ) : CoachHint

    data class Demo(
        val gesture: Gesture,
    ) : CoachHint {
        fun position(elapsedMs: Long): Finger = Finger(x(elapsedMs), y(elapsedMs))

        fun x(timeMs: Long): Float = interpolate(gesture.from.x, gesture.to.x, timeMs)

        fun y(timeMs: Long): Float = interpolate(gesture.from.y, gesture.to.y, timeMs)

        private fun interpolate(
            from: Float,
            to: Float,
            timeMs: Long,
        ): Float {
            val t = (timeMs.toFloat() / MOVE_MS).coerceIn(START, END)
            return from + (to - from) * t
        }

        fun opacity(elapsedMs: Long): Float =
            ((DURATION_MS - elapsedMs.toFloat()) / (DURATION_MS - MOVE_MS)).coerceIn(START, END) * ALPHA

        private companion object {
            const val START = 0f
            const val END = 1f
            const val MOVE_MS = 950f
            const val DURATION_MS = 1200f
            const val ALPHA = 0.6f
        }
    }
}

/** One instance per title. Persist seen in that title's view state. */
internal class GestureCoach<Surface : Any>(
    restored: Set<Surface> = emptySet(),
) {
    var seen: Set<Surface> = Collections.unmodifiableSet(restored.toSet())
        private set

    /** He has done it by himself, so nobody shows it to him. */
    fun learnt(surface: Surface) {
        seen = Collections.unmodifiableSet(seen + surface)
    }

    fun open(
        surface: Surface,
        gesture: Gesture,
        enabled: Boolean,
        reduceMotion: Boolean,
        caption: String,
    ): CoachHint? {
        if (!enabled || surface in seen) return null
        learnt(surface)
        return if (reduceMotion) CoachHint.Caption(caption) else CoachHint.Demo(gesture)
    }

    /** The tool was closed before he could see the hint, so the next opening shows it again. */
    fun takeBack(surface: Surface) {
        seen = Collections.unmodifiableSet(seen - surface)
    }
}
