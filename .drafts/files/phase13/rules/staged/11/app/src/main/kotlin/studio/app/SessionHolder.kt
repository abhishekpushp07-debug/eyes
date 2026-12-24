package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack

internal class SessionHolder(
    private val graph: AppGraph,
    private val owner: CoroutineScope,
) {
    private val writer = Mutex()
    private var foreground = false
    private var active: TitleSession? = null
    private var lease: Job? = null

    suspend fun open(
        id: TitleId,
        preview: (TitlePack) -> Unit = {},
    ): BootResult =
        writer.withLock {
            release()
            val job = SupervisorJob(owner.coroutineContext[Job])
            val scope = CoroutineScope(owner.coroutineContext + job)
            try {
                val result = TitleBoot(graph).open(scope, id, preview)
                if (result is BootResult.Ready) {
                    lease = job
                    active = result.session
                    if (foreground) result.session.intent(Intent.Resume)
                }
                result
            } finally {
                if (lease !== job) withContext(NonCancellable) { job.cancelAndJoin() }
            }
        }

    suspend fun start() {
        writer.withLock {
            foreground = true
            active?.intent(Intent.Resume)
        }
    }

    suspend fun stop(): Boolean =
        writer.withLock {
            foreground = false
            val session = active ?: return@withLock true
            session.intent(Intent.Pause)
            withTimeoutOrNull(FLUSH_LIMIT_MS) {
                session.state.first { it.director.mode == DirectorMode.PAUSED || it.status != SessionStatus.PLAYING }
                session.flush()
            } ?: false
        }

    suspend fun close() {
        writer.withLock { release() }
    }

    private suspend fun release() {
        val session = active ?: return
        withContext(NonCancellable) {
            session.intent(Intent.Close)
            session.state.first { it.status == SessionStatus.CLOSED }
            lease?.cancelAndJoin()
            lease = null
            active = null
        }
    }
}

private const val FLUSH_LIMIT_MS = 500L
