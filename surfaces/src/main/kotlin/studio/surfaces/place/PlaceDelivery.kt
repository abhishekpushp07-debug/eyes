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
import studio.ui.phone.shell.LocalAnswerAgain
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.Submission
import studio.ui.phone.shell.rememberSubmission

/**
 * His yes in the [question] that [frame] asks when the room opens: made once, and it outlives every new picture of the
 * story. When the question is gone the room offers no yes any more.
 */
@Composable
internal fun TitleSession.rememberDelivery(
    frame: SessionState,
    question: Int,
    host: SurfaceHost<Target>,
): PlaceDelivery {
    val send = rememberSubmission(frame)
    val miss = LocalAnswerMiss.current
    val again = LocalAnswerAgain.current
    return remember(this, question, frame.playback, host, miss, again) { PlaceDelivery(this, send, host, again, miss) }
}

/**
 * Hands an answer to the phone as the story stands when it goes. What nobody asks for is a [miss]. What was given before
 * is said [again], and where nobody can say that it is a miss too. A yes that has to wait for the story goes once, with
 * the last thing he confirmed.
 */
@Stable
internal class PlaceDelivery(
    private val session: TitleSession,
    private val send: Submission?,
    private val host: SurfaceHost<Target>,
    private val again: ((SessionState) -> Unit)? = null,
    private val miss: (SessionState) -> Unit,
) {
    private var yes: ((question: Int) -> Unit)? = null

    fun submit(target: Target): Unit =
        whenItWaits { question ->
            val now = session.state.value
            session.routeAnswer(now, Input.Submit(question, target), miss) {
                if (Places.answered(now, target)) (again ?: miss)(now) else host.submit(target)
            }
        }

    /** At once, or as soon as the story waits for this question again. */
    fun whenItWaits(deed: (question: Int) -> Unit) {
        yes = deed
        send?.invoke { question ->
            val last = yes
            yes = null
            last?.invoke(question)
            null // The host has it, and closes the page when the story takes it.
        }
    }
}
