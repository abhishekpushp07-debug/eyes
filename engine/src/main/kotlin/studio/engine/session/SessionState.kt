package studio.engine.session

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.InteractionView
import studio.kernel.Problem
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

public enum class SessionStatus { BOOTING, PLAYING, EPISODE_ENDED, FAULTED, CLOSED }

/** A single publication pairs a reveal boundary with the world that produced it. */
public data class SessionState(
    val view: RevealedWorld,
    val director: DirectorState,
    val status: SessionStatus,
    val readThrough: PersistentMap<ThreadId, Int> = persistentMapOf(),
    val lastRejection: Problem? = null,
) {
    public val interaction: InteractionView? get() = view.interaction
    public val storyClock: StoryInstant? get() = view.storyClock
}
