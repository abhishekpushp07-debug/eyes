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
import studio.engine.session.SaveHealth
import studio.engine.session.SessionState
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
    private var covered = false
    private var active: TitleSession? = null
    private var lease: Job? = null

    suspend fun open(
        id: TitleId,
        advance: Boolean = false,
        preview: (TitlePack) -> Unit = {},
    ): BootResult =
        writer.withLock {
            release()
            val loaded = load(id, preview)
            val result = if (advance && loaded is BootResult.Ready) continuePlaying(loaded) else loaded
            if (foreground && !covered && result is BootResult.Ready) result.session.intent(Intent.Resume)
            result
        }

    private suspend fun continuePlaying(loaded: BootResult.Ready): BootResult {
        var result: BootResult = BootResult.Failure.Storage
        try {
            result = withTimeoutOrNull(CONTINUE_LIMIT_MS) { loaded.continueEpisode() } ?: BootResult.Failure.Storage
            return result
        } finally {
            // A stuck reader cannot drain Close. Cancellation releases the actor and its single-writer lease.
            if (result !is BootResult.Ready) withContext(NonCancellable) { retire() }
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
            if (!covered) active?.intent(Intent.Resume)
        }
    }

    /** The settings lie over the phone. Nobody speaks and no time runs behind the player's back. */
    suspend fun cover(over: Boolean) {
        writer.withLock {
            if (covered == over) return@withLock
            covered = over
            if (foreground) active?.intent(if (over) Intent.Pause else Intent.Resume)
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
            retire()
        }
    }

    private suspend fun retire() {
        lease?.cancelAndJoin()
        lease = null
        active = null
    }
}

/** A solo boot or library play can advance. Hold the writer through the pack read and first save. */
private suspend fun BootResult.Ready.continueEpisode(): BootResult {
    val previous = session.state.value
    if (previous.notice != null) return this
    val number = pack.nextEpisode(previous) ?: return this
    if (previous.lastRejection != null || !session.flush()) return BootResult.Failure.Storage
    session.intent(Intent.StartEpisode(number))
    session.intent(Intent.Pause)
    val saved = session.flush()
    val next = session.state.value
    return next.continuationFailure(previous, number, saved) ?: this
}

private fun SessionState.continuationFailure(
    previous: SessionState,
    number: Int,
    saved: Boolean,
): BootResult.Failure? {
    val key = previous.episode
    return when {
        lastRejection != null || episode == key -> BootResult.Failure.PackMissing
        episode != key.copy(episode = number) -> BootResult.Failure.PackDamaged
        playback == previous.playback || !readyToResume() -> BootResult.Failure.PackDamaged
        !saved || saveHealth != SaveHealth.OK -> BootResult.Failure.Storage
        else -> null
    }
}

private fun SessionState.readyToResume(): Boolean =
    status == SessionStatus.EPISODE_ENDED || (status == SessionStatus.PLAYING && director.mode == DirectorMode.PAUSED)

// Slow storage can exceed five seconds. A stalled reader must still release the single-writer lease.
private const val CONTINUE_LIMIT_MS = 15_000L
private const val FLUSH_LIMIT_MS = 500L
