package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import studio.kernel.WallClock

private const val INPUT_MS = 500L
private const val PROGRESS_MS = 2_000L
private const val FLUSH_MS = 500L
private const val ZERO = 0L

private data class Write<T>(
    val version: Long,
    val value: T,
    val due: Long,
    val input: Boolean,
)

private data class Started(
    val version: Long,
    val at: Long,
    val inputAt: Long?,
)

private data class Completion(
    val version: Long,
    val ok: Boolean,
)

/**
 * One actor supplies immutable snapshots. Acknowledgement belongs to the completed atomic write.
 * In-memory progress can lead that boundary while IO is pending or the device cannot write.
 */
internal class Autosave<T>(
    scope: CoroutineScope,
    io: CoroutineDispatcher,
    private val clock: WallClock,
    private val report: (T, SaveHealth) -> Unit = { _, _ -> },
    private val write: suspend (T) -> Boolean,
) {
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val pending = MutableStateFlow<Write<T>?>(null)
    private val completed = MutableStateFlow(Completion(ZERO, true))
    private val lastStart = MutableStateFlow<Started?>(null)
    private val retry = WriteRetry(clock)
    private val force = MutableStateFlow(ZERO)
    private val worker =
        scope.launch(io) {
            for (signal in wake) {
                val request = next() ?: continue
                val now = clock.monotonicMs()
                lastStart.value = Started(request.version, now, if (request.input) now else lastStart.value?.inputAt)
                val ok = write(request.value)
                retry.record(ok)
                report(request.value, retry.health)
                force.compareAndSet(request.version, ZERO)
                completed.value = Completion(request.version, ok)
                if (!ok) wake.trySend(Unit)
            }
        }

    fun offer(
        value: T,
        input: Boolean,
    ) {
        val prior = pending.value
        val now = clock.monotonicMs()
        val started = lastStart.value
        val next = if (input) started?.inputAt?.plus(INPUT_MS) else started?.at?.plus(PROGRESS_MS)
        val before = prior?.takeIf { it.version > (started?.version ?: ZERO) }
        val due = minOf(before?.due ?: Long.MAX_VALUE, next ?: now).coerceAtLeast(now)
        pending.value = Write((prior?.version ?: ZERO).inc(), value, due, input || before?.input == true)
        wake.trySend(Unit)
    }

    /** An explicit flush can interrupt backoff, including one retry on a transient failure. */
    suspend fun flush(): Boolean = withTimeoutOrNull(FLUSH_MS) { forceOne() || forceOne() } ?: false

    private suspend fun forceOne(): Boolean {
        val latest = pending.value ?: return true
        val previous = completed.value
        if (previous.version == latest.version && previous.ok) return true
        val version = if (previous.version == latest.version) latest.version.inc() else latest.version
        force.value = version
        pending.value = latest.copy(version = version, due = clock.monotonicMs())
        wake.trySend(Unit)
        return completed.first { it.version >= version }.ok
    }

    fun close() {
        worker.cancel()
        wake.cancel()
    }

    private suspend fun next(): Write<T>? {
        while (true) {
            val prior = completed.value
            val current = pending.value?.takeUnless { prior.ok && it.version <= prior.version } ?: return null
            val due = if (force.value == current.version) current.due else maxOf(current.due, retry.due)
            val remaining = due - clock.monotonicMs()
            if (remaining <= ZERO) return current
            withTimeoutOrNull(remaining) { wake.receive() }
        }
    }
}
