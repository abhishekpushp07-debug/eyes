package studio.ui.phone.clock

import androidx.compose.runtime.Immutable
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy

/**
 * What the player has said about time. [chosen] counts for every title and is null until he says something. [met] means
 * that he has seen the first countdown of this title. [needsTime]: he listens to the screen or moves by a switch.
 */
@Immutable
public data class PlayerTime(
    val chosen: TimePolicy? = null,
    val met: Boolean = false,
    val needsTime: Boolean = false,
) {
    /** What stands first among the three, and what holds when he closes the sheet without a word. */
    val suggested: TimePolicy
        get() = chosen ?: if (needsTime) TimePolicy.Untimed else TimePolicy.Standard

    /**
     * The first countdown of a title stands until he has said something, so reading the three choices takes nothing from
     * him. Before it [counts] everything goes on as it will: a call does not wait for his tap because no clock has run yet.
     */
    public fun policy(counts: Boolean): TimePolicy = if (met || !counts) suggested else TimePolicy.Untimed
}

/** What the story has written for the clock that begins to run now, on the question or the stretch around it. */
public val DirectorState.countdownMs: Long?
    get() = (deadline?.totalMs ?: span?.totalMs?.takeIf { it > NO_TIME })?.div(timePolicy.allowance)

private const val NO_TIME = 0L
