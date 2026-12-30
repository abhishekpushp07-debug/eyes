package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.query.submitAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input

/** Takes the number of the question, and gives what he hands in. */
public typealias Submission = (answer: (question: Int) -> Input.Submit?) -> Unit

/**
 * The way to answer the open question, for every page that asks once more whether this is the answer. The story may publish
 * meanwhile, and that takes nothing back: what he confirms goes to the story as it stands then. Only another question makes
 * it another way, so a page remembers its asking by it and never by the frame. Null while nothing is asked.
 *
 * When the story is in the middle of something, his yes waits for it. Otherwise it would be gone and nobody would tell him.
 */
@Composable
public fun TitleSession.rememberSubmission(frame: SessionState): Submission? {
    val question = frame.interaction?.index ?: return null
    val playback = frame.playback
    val miss = LocalAnswerMiss.current
    val life = LocalLifecycleOwner.current
    return remember(this, question, playback, miss, life) {
        { answer ->
            val asks = { now: SessionState -> now.playback == playback && now.interaction?.index == question }
            life.lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                state.first { now -> !asks(now) || (now.decisionContext != null && took(now, answer(question), miss)) }
            }
        }
    }
}

/** False only when a newer frame overtook this one. What the story does not take at all is not tried again. */
private fun TitleSession.took(
    now: SessionState,
    answer: Input.Submit?,
    miss: (SessionState) -> Unit,
): Boolean = answer == null || submitAnswer(now, answer, miss) || state.value === now
