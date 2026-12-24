package studio.sim

import java.util.BitSet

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
