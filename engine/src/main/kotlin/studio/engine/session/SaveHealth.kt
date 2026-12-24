package studio.engine.session

import studio.kernel.WallClock

public sealed interface SaveHealth {
    public data object OK : SaveHealth

    public data class FAILING(
        val since: Long,
    ) : SaveHealth

    public fun showWarning(nowMs: Long): Boolean = this is FAILING && nowMs - since >= WARN_MS
}

/** Deadlines use monotonic time. The UI receives the first failure's wall time for a single quiet warning. */
internal class WriteRetry(
    private val clock: WallClock,
) {
    private var failures = INITIAL
    var health: SaveHealth = SaveHealth.OK
        private set
    var due: Long = NOW
        private set

    fun record(success: Boolean) {
        if (success) {
            health = SaveHealth.OK
            failures = INITIAL
            due = NOW
        } else {
            if (health == SaveHealth.OK) health = SaveHealth.FAILING(clock.epochMs())
            due = clock.monotonicMs() + WAIT[failures]
            failures = failures.inc().coerceAtMost(WAIT.lastIndex)
        }
    }
}

internal fun SessionState.acknowledge(
    count: Int,
    health: SaveHealth,
): SessionState = copy(committedInputs = if (health == SaveHealth.OK) count else committedInputs, saveHealth = health)

private const val NOW = 0L
private const val WARN_MS = 30_000L
private const val FIRST_RETRY_MS = 1_000L
private const val SECOND_RETRY_MS = 5_000L
private const val THIRD_RETRY_MS = 30_000L
private const val MAX_RETRY_MS = 60_000L
private val WAIT = longArrayOf(FIRST_RETRY_MS, SECOND_RETRY_MS, THIRD_RETRY_MS, MAX_RETRY_MS)
