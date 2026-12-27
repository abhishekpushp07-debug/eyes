package studio.app

import studio.engine.world.AttemptState

internal data class SeasonAttempt(
    val index: Int,
    val state: AttemptState,
    val settled: Int?,
)

internal data class SeasonCoverage(
    val number: Int,
    val answered: Int,
    val unseen: Int,
    val recordedUnsettled: Int,
)

internal fun seasonCoverage(
    number: Int,
    indices: IntRange,
    omissions: Set<Int>,
    attempts: List<SeasonAttempt>,
): SeasonCoverage {
    check(omissions.all { it in indices }) { "Episode $number invalid omission" }
    val recorded = attempts.map { it.index }.toSet()
    check(recorded.size == attempts.size && recorded.all { it in indices }) { "Episode $number invalid records" }
    val resolved = attempts.filter { it.state == AttemptState.RESOLVED && it.settled != null }
    val expected = indices.toSet() - omissions
    check(resolved.map { it.index }.toSet() == expected) { "Episode $number settled interactions differ" }
    return SeasonCoverage(number, resolved.size, (omissions - recorded).size, (omissions intersect recorded).size)
}
