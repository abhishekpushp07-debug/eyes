package studio.engine.session

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.InteractionView
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Problem
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext

public enum class SessionStatus { BOOTING, PLAYING, EPISODE_ENDED, FAULTED, CLOSED }

/** A single publication pairs a reveal boundary with the world that produced it. */
@Suppress("LongParameterList")
public data class SessionState(
    val view: RevealedWorld,
    val director: DirectorState,
    val status: SessionStatus,
    val readThrough: PersistentMap<ThreadId, Int> = persistentMapOf(),
    val lastRejection: Problem? = null,
    val committedInputs: Int = 0,
    val notice: SessionNotice? = null,
    val saveHealth: SaveHealth = SaveHealth.OK,
    val viewState: ViewState = ViewState(readThrough = readThrough),
) {
    public val interaction: InteractionView? get() = view.interaction
    public val storyClock: StoryInstant? get() = view.storyClock
}

internal const val INITIAL = 0

internal fun SessionState.advance(
    screen: DirectorState,
    visible: World,
    episode: EpisodePack,
    restart: Boolean,
    accepted: Boolean,
): SessionState {
    if (status == SessionStatus.FAULTED && !restart) return copy(director = screen)
    val view =
        this.view.takeIf { it.raw === visible && it.revealed == screen.revealed }
            ?: RevealedWorld(visible, screen.revealed, episode)
    val status = visible.status(screen)
    val activeView = if (restart) ViewState() else viewState
    val markers = activeView.readThrough.withVisibleItems(screen, view)
    return copy(
        view = view,
        director = screen,
        status = status,
        readThrough = markers,
        viewState = activeView.copy(readThrough = markers),
        lastRejection = this.lastRejection.takeUnless { accepted || restart },
        committedInputs = if (restart) INITIAL else this.committedInputs,
    )
}

private fun PersistentMap<ThreadId, Int>.withVisibleItems(
    screen: DirectorState,
    view: RevealedWorld,
): PersistentMap<ThreadId, Int> {
    val thread = screen.focus as? OpContext.InThread
    if (screen.locked || thread == null) return this
    val latest = view.items(thread).lastOrNull() ?: return this
    return putting(thread.id, latest.seq)
}

private fun World.status(screen: DirectorState): SessionStatus =
    when {
        status == Status.FAULTED -> SessionStatus.FAULTED
        screen.mode == DirectorMode.ENDED -> SessionStatus.EPISODE_ENDED
        else -> SessionStatus.PLAYING
    }

internal fun SessionState.justEnded(previous: SessionState): Boolean =
    status == SessionStatus.EPISODE_ENDED && previous.status != status
