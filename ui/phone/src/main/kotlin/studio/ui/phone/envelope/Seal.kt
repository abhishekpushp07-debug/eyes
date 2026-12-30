package studio.ui.phone.envelope

import androidx.compose.animation.core.FastOutSlowInEasing

/** How far a sentence is put away. The picture may stop anywhere: what it shows stood in the story before it began. */
public object Seal {
    public const val OPEN: Float = 0f
    public const val CLOSED: Float = 1f
    public const val MS: Int = 600

    /** Folded, slid in with the flap down, stamped. With reduced motion only these stills are shown, as long as the moves. */
    private const val STEPS = 3

    public fun still(progress: Float): Float = (progress * STEPS).toInt().toFloat() / STEPS

    internal fun fold(progress: Float): Float = part(progress, OPEN, FOLDED)

    internal fun slide(progress: Float): Float = part(progress, FOLDED, INSIDE)

    internal fun flap(progress: Float): Float = part(progress, INSIDE, DOWN)

    internal fun stamp(progress: Float): Float = part(progress, DOWN, CLOSED)

    private fun part(
        progress: Float,
        from: Float,
        to: Float,
    ): Float = FastOutSlowInEasing.transform(((progress - from) / (to - from)).coerceIn(OPEN, CLOSED))

    private const val FOLDED = 1f / STEPS
    private const val INSIDE = 1f / 2
    private const val DOWN = 2f / STEPS
}
