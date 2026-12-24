package studio.sim

import java.util.BitSet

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

internal class ExecutionCounts(
    val ops: BitSet,
    val picks: Map<OptionKey, Int>,
    val counts: Map<MoveKind, Int>,
)

internal class RunTrace<W : Any, I : Any>(
    val journal: List<I>,
    val world: W,
    execution: ExecutionCounts,
    val stop: Stop,
    val evidence: RouteEvidence? = null,
) {
    val ops = execution.ops
    val picks = execution.picks
    val counts = execution.counts
}
