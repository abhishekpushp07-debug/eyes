package studio.apps.chat

import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.testkit.Fixtures

private const val EPISODE_SIZE = 40
private const val DESTINATION = 97
private const val COLUMNS = 6
private const val ORDINAL = 0
private const val LIVE_HASH = 1
private const val REPLAY_HASH = 2
private const val LINE = 3
private const val COUNT = 4
private const val TAIL_SIZE = 5
private const val NO_THREAD = -1
private const val TAIL_LIMIT = 3
private const val NONE = 0
private const val FIRST_INPUT = 1

/**
 * The independent engine run supplies only hashes, mapped line boundaries and counts.
 * Expected UI content must be reviewed separately, including the badge state and clock.
 */
internal class ReplayReference private constructor(
    private val rows: List<ReferenceRow>,
) {
    val size: Int get() = rows.size

    fun verifyWorld(world: World) = verifyPrefix(world.stats.inputs, WorldHash.of(world))

    fun verifyPrefix(
        inputCount: Int,
        worldHash: String,
    ) {
        val row = checkNotNull(rows.getOrNull(inputCount - FIRST_INPUT)) { "Missing engine checkpoint" }
        check(row.hash == worldHash) { "Engine checkpoint mismatch" }
    }

    fun compareUi(
        reviewed: List<UiCheckpoint>,
        actual: EpisodeProof<String>,
        actions: Int,
        elapsedMs: Long,
    ): FlowCounts {
        val endpoint = checkNotNull(rows.getOrNull(EPISODE_SIZE - FIRST_INPUT)) { "Short engine run" }
        check(endpoint.lastLine == DESTINATION) { "Source boundary mismatch" }
        val expected = EpisodeProof(reviewed, endpoint.hash, EPISODE_SIZE, endpoint.lastLine)
        return compareEpisode(expected, actual, actions, elapsedMs)
    }

    companion object {
        private val sha256 = Regex("[0-9a-f]{64}")

        fun load(): ReplayReference =
            parse(Fixtures.read("engine/build/reports/live07/prefixes.tsv").trimEnd('\n', '\r').lines())

        fun parse(lines: List<String>): ReplayReference {
            check(lines.isNotEmpty())
            val points = mutableListOf<ReferenceRow>()
            for (line in lines) {
                val parts = line.split('\t')
                check(parts.size == COLUMNS)
                check(parts[ORDINAL].toIntOrNull() == points.size + FIRST_INPUT)
                check(sha256.matches(parts[LIVE_HASH]) && parts[LIVE_HASH] == parts[REPLAY_HASH])
                val source = checkNotNull(parts[LINE].toIntOrNull())
                val count = checkNotNull(parts[COUNT].toIntOrNull())
                val tail = checkNotNull(parts[TAIL_SIZE].toIntOrNull())
                check(source >= (points.lastOrNull()?.lastLine ?: FIRST_INPUT))
                check(count >= (points.lastOrNull()?.rows ?: NONE))
                check(tail in NO_THREAD..minOf(count, TAIL_LIMIT))
                points += ReferenceRow(parts[LIVE_HASH], source, count)
            }
            return ReplayReference(points)
        }
    }
}

private class ReferenceRow(
    val hash: String,
    val lastLine: Int,
    val rows: Int,
)
