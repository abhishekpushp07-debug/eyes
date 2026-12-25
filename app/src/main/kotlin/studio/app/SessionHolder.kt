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
import studio.engine.session.ViewState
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
        advance: Boolean = false,
        preview: (TitlePack) -> Unit = {},
    ): BootResult =
        writer.withLock {
            release()
            val result = load(id, preview)
            if (result is BootResult.Ready) {
                val failure = if (advance) result.continueSeason() else null
                if (failure != null) {
                    release()
                    return@withLock failure
                }
                if (foreground) result.session.intent(Intent.Resume)
            }
            result
        }

    /** The mailbox barrier includes the pack read and the first save of the next episode. */
    private suspend fun BootResult.Ready.continueSeason(): BootResult.Failure? {
        val number = pack.nextEpisode(session.state.value) ?: return null
        session.intent(Intent.StartEpisode(number))
        session.intent(Intent.Pause)
        val saved = session.flush()
        return when {
            session.state.value.episode.episode != number -> BootResult.Failure.PackMissing
            !saved -> BootResult.Failure.Storage
            else -> null
        }
    }

    /** A hub action must never clear or close a newly opened reader. */
    suspend fun reset(id: TitleId): Boolean =
        writer.withLock {
            if (active != null) return@withLock false
            withContext(graph.dispatchers.io) { graph.store(id).clear() }
            true
        }

    suspend fun restart(id: TitleId): Boolean =
        writer.withLock {
            if (active != null) return@withLock false
            try {
                val result = load(id) {}
                if (result !is BootResult.Ready) return@withLock false
                val session = result.session
                session.intent(Intent.View(ViewState(route = "title")))
                session.intent(Intent.RestartEpisode)
                session.flush() && session.state.value.lastRejection == null
            } finally {
                release()
                graph.recovery.enter(null)
            }
        }

    private suspend fun load(
        id: TitleId,
        preview: (TitlePack) -> Unit,
    ): BootResult {
        val job = SupervisorJob(owner.coroutineContext[Job])
        val scope = CoroutineScope(owner.coroutineContext + job)
        return try {
            val result = TitleBoot(graph).open(scope, id, preview)
            if (result is BootResult.Ready) {
                lease = job
                active = result.session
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
