package studio.sim

import studio.kernel.Rng

internal fun interface Policy<I : Any> {
    fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I>
}

internal enum class Stop {
    ENDED,
    FAULTED,
    SOFT_LOCK,
    BUDGET,
}

internal enum class MoveKind {
    SEND,
    CHOOSE,
    PRESENT,
    TARGET,
    FILL,
    CLAIM,
    DECLINE,
    DISMISS,

    /** The player does nothing until the clock of the question has run out. */
    WAIT,
}

internal data class OptionKey(
    val interaction: Int,
    val option: Int,
)

internal data class Move<I : Any>(
    val input: I,
    val kind: MoveKind,
    val key: OptionKey? = null,
    val right: Boolean? = null,
)
