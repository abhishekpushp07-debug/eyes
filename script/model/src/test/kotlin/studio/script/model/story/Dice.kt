package studio.script.model.story

import studio.kernel.Rng

/** Draws in a fixed order: the same seed gives the same walls on every computer. */
@Suppress("MagicNumber") // A coin has two sides.
internal class Dice(
    seed: Long,
) {
    private var rng = Rng(seed)

    /** From [from] up to but not including [until]. */
    fun draw(
        from: Int,
        until: Int,
    ): Int {
        val (value, next) = rng.nextInt(until - from)
        rng = next
        return from + value
    }

    fun coin(): Boolean = draw(0, 2) == 0
}
