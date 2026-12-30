package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import studio.engine.place.Places
import studio.engine.place.answered
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.Submission
import studio.ui.phone.shell.rememberSubmission

/**
 * His yes in the [question] that [frame] asks: made once, and it outlives every new picture of the story. While the story
 * asks nothing or something else, a new one gives nothing.
 */
@Composable
internal fun TitleSession.rememberDelivery(
    frame: SessionState,
    question: Int,
    host: SurfaceHost<Target>,
): PlaceDelivery {
    val send = rememberSubmission(frame).takeIf { frame.interaction?.index == question }
    val miss = LocalAnswerMiss.current
    return remember(this, question, frame.playback, host, miss) { PlaceDelivery(this, send, host, miss) }
}

/**
 * Hands an answer to the phone as the story stands when it goes. What nobody asks for and what was given before is a
 * [miss]. A yes that has to wait for the story goes once, with the last thing he confirmed.
 */
@Stable
internal class PlaceDelivery(
    private val session: TitleSession,
    private val send: Submission?,
    private val host: SurfaceHost<Target>,
    private val miss: (SessionState) -> Unit,
) {
    private var yes: ((question: Int) -> Unit)? = null

    fun submit(target: Target): Unit =
        whenItWaits { question ->
            val now = session.state.value
            session.routeAnswer(now, Input.Submit(question, target), miss) {
                if (Places.answered(now, target)) miss(now) else host.submit(target)
            }
        }

    /** At once, or as soon as the story waits for this question again. */
    fun whenItWaits(deed: (question: Int) -> Unit) {
        val waits = yes != null
        yes = deed
        if (waits) return
        send?.invoke { question ->
            val last = yes
            yes = null
            last?.invoke(question)
            null // The host has it, and closes the page when the story takes it.
        }
    }
}
