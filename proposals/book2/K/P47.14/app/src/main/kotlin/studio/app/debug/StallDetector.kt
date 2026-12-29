package studio.app.debug

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Give each foreground run one watchdog. Use monotonic uptime and nonthrowing diagnostic sinks. */
internal class StallDetector(
    private val nowMs: () -> Long,
    private val onStall: (Stall) -> Unit,
    private val onReceiver: (name: String, elapsedMs: Long) -> Unit,
) {
    data class Stall(val waitMs: Long, val stack: List<StackTraceElement>)

    suspend fun watch(
        debug: Boolean,
        interfaceTest: Boolean,
        main: CoroutineContext,
        worker: CoroutineContext,
        mainThread: Thread,
        pause: suspend (Long) -> Unit = { delay(it) },
    ) {
        if (!debug && !interfaceTest) return
        withContext(worker) {
            while (isActive) {
                val sent = nowMs()
                val acknowledgement = async(main) { nowMs() }
                do {
                    pause(10L)
                } while (!acknowledgement.isCompleted && nowMs() - sent < LIMIT_MS)

                if (!acknowledgement.isCompleted) {
                    val waited = nowMs() - sent
                    val stack = mainThread.stackTrace.toList()
                    if (!acknowledgement.isCompleted) {
                        onStall(Stall(waited, stack))
                        // Keep one ping outstanding through a long freeze.
                        acknowledgement.await()
                        continue
                    }
                }
                val waited = acknowledgement.await() - sent
                // A late watchdog must not attribute an unrelated stack to an earlier stall.
                if (waited >= LIMIT_MS) onStall(Stall(waited, emptyList()))
            }
        }
    }

    inline fun <T> timeReceiver(name: String, receive: () -> T): T {
        val start = nowMs()
        try {
            return receive()
        } finally {
            onReceiver(name, nowMs() - start)
        }
    }

    private companion object {
        const val LIMIT_MS = 100L
    }
}
