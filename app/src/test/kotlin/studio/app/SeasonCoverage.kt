package studio.app

import studio.engine.world.AttemptState
import studio.kernel.Hash
import studio.testkit.Fixtures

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

// The first-right flags bypass these zero-based questions. Other branches exercise them.
private const val E1_REPLY = 15
private const val E3_REPLY = 7
private const val E5_FIRST = 9
private const val E5_LAST = 14
private val skipped =
    listOf(setOf(E1_REPLY), emptySet(), setOf(E3_REPLY), emptySet(), (E5_FIRST..E5_LAST).toSet(), emptySet())

// Seed 2503 follows BEST in Episode 1. Its skipped question IDs differ in Episodes 5 and 6.
// These are zero-based fixture IDs, independent of the recorded attempts in the mounted run.
private const val CHANGED_EPISODES = 2
private const val E5_PAIR_START = 5
private const val E5_PAIR_END = 6
private const val E5_BEFORE_BRANCH = 8
private const val E5_LATE = 12
private const val E6_SEED_SKIP = 11
private val seededSkips =
    skipped.dropLast(CHANGED_EPISODES) +
        listOf(setOf(E5_PAIR_START, E5_PAIR_END, E5_BEFORE_BRANCH, E5_FIRST, E5_LATE, E5_LAST), setOf(E6_SEED_SKIP))

// Independent zero-based exclusions for each carried branch. An alternate E1 restores WHY at the cue.
private const val E3_LEAVE = 8
private const val E5_SWITCH = 10
private const val E5_BOTTLE = 11
private const val E5_LAST_PAIR = 13
private val cueSkips =
    listOf(
        emptySet(),
        emptySet(),
        setOf(E3_LEAVE),
        emptySet(),
        (E5_SWITCH..E5_LAST).toSet() + E5_BEFORE_BRANCH,
        emptySet(),
    )
private val unsignedSkips =
    skipped.dropLast(CHANGED_EPISODES) + listOf((E5_FIRST..E5_LAST).toSet() - E5_LATE, emptySet())
private val switchSkips =
    skipped.dropLast(CHANGED_EPISODES) + listOf(setOf(E5_FIRST, E5_BOTTLE, E5_LATE, E5_LAST_PAIR), emptySet())

internal fun seasonHashes(): String {
    val root = "build/titles/${referenceId().value}"
    val files = listOf("title.pack") + (FIRST_LATER.dec()..SEASON_LENGTH).map { "s1/e0$it.pack" }
    return files.joinToString(",") { Hash.sha256(Fixtures.bytes("$root/$it")).hex }
}

internal fun reportSettlements(
    path: SeasonPath,
    finished: List<SliceTwin>,
    hashes: String,
) {
    check(hashes == seasonHashes())
    val revision = System.getProperty("studio.captureRevision") ?: return
    val ids =
        finished.joinToString("/") { twin ->
            checkNotNull(twin.step.world.result)
                .attempts
                .filter { it.state == AttemptState.RESOLVED && it.settled != null }
                .map { it.index }
                .sorted()
                .joinToString(",")
        }
    System.out.appendLine("settlements=$path revision=$revision packs=$hashes ids=$ids")
}

internal fun SliceTwin.coverage(path: SeasonPath): SeasonCoverage {
    val number = pack.header.episode
    val omissions =
        when (path) {
            SeasonPath.FIRST_RIGHT -> skipped
            SeasonPath.SEEDED -> seededSkips
            SeasonPath.CUE -> cueSkips
            SeasonPath.UNSIGNED -> unsignedSkips
            SeasonPath.SWITCH_MISSED -> switchSkips
        }[number.dec()]
    val attempts = checkNotNull(step.world.result).attempts.map { SeasonAttempt(it.index, it.state, it.settled) }
    return seasonCoverage(number, pack.interactions.indices, omissions, attempts)
}
