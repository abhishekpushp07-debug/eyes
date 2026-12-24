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
    private val write: suspend (T) -> Boolean,
) {
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val pending = MutableStateFlow<Write<T>?>(null)
    private val completed = MutableStateFlow(Completion(ZERO, true))
    private val lastStart = MutableStateFlow<Write<T>?>(null)
    private val worker =
        scope.launch(io) {
            for (signal in wake) {
                val request = next() ?: continue
                lastStart.value = request.copy(due = clock.monotonicMs())
                val ok = write(request.value)
                completed.value = Completion(request.version, ok)
            }
        }

    fun offer(
        value: T,
        input: Boolean,
    ) {
        val prior = pending.value
        val now = clock.monotonicMs()
        val interval = if (input) INPUT_MS else PROGRESS_MS
        val started = lastStart.value
        val due = started?.due?.plus(interval)?.coerceAtLeast(now) ?: now
        val before = prior?.takeIf { it.version > (started?.version ?: ZERO) }?.due ?: due
        pending.value = Write((prior?.version ?: ZERO).inc(), value, minOf(before, due))
        wake.trySend(Unit)
    }

    suspend fun flush(): Boolean {
        val latest = pending.value ?: return true
        val previous = completed.value
        if (previous.version == latest.version && previous.ok) return true
        val version = if (previous.version == latest.version) latest.version.inc() else latest.version
        pending.value = latest.copy(version = version, due = clock.monotonicMs())
        wake.trySend(Unit)
        return withTimeoutOrNull(FLUSH_MS) { completed.first { it.version >= version }.ok } ?: false
    }

    fun close() {
        worker.cancel()
        wake.cancel()
    }

    private suspend fun next(): Write<T>? {
        while (true) {
            val current = pending.value?.takeIf { it.version > completed.value.version } ?: return null
            val remaining = current.due - clock.monotonicMs()
            if (remaining <= ZERO) return current
            withTimeoutOrNull(remaining) { wake.receive() }
        }
    }
}
