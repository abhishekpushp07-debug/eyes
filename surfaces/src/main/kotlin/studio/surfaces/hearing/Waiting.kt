package studio.surfaces.hearing

import kotlinx.coroutines.flow.first
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.session.TitleSession

/** Something ends without him: his question, a stretch of real time, or the wait before his own words are sent. */
internal val DirectorState.runsOut: Boolean
    get() = ready?.autoSendRemainingMs != null || (timePolicy != TimePolicy.Untimed && (deadline ?: span) != null)

/** Whoever puts the phone down, or is called, in the quiet has laid his paper down all the same. The room answers when he is back. */
internal suspend fun TitleSession.untilHeIsBack() {
    val _ = state.first { !it.director.locked && it.director.mode != DirectorMode.PAUSED }
}
