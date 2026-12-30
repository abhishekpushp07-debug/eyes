package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.ui.phone.examine.UNLOCK

/** Brings him to a place of the phone. */
public val LocalAnswerLead: ProvidableCompositionLocal<suspend (Ctx) -> Unit> = staticCompositionLocalOf { {} }

/** [content] lies over the page that asked. Whoever answers in it wants to see what is said there, so it goes first. */
@Composable
public fun answersClose(
    close: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shut by rememberUpdatedState(close)
    val shell = LocalAnswerLead.current
    val ui = rememberCoroutineScope()
    val lead: suspend (Ctx) -> Unit =
        remember(shell, ui) {
            { to ->
                ui.launch { shut() }.join()
                shell(to)
            }
        }
    CompositionLocalProvider(LocalAnswerLead provides lead, content = content)
}

/**
 * Where he hears what the story says to his answer: where it was asked. A code is said to nobody. Whoever opens a phone
 * stands on its home and has not opened a conversation.
 */
internal val SessionState.repliesIn: Ctx? get() = decisionContext.takeIf { interaction?.tool != UNLOCK }

/**
 * The way of every page that takes an answer: he stands before the reply when it is told, as after a tool. If nobody
 * has named what he hands in, the story knows nothing of it: he stays with the page, and the line beside his finger
 * says so. False: not taken.
 */
@Composable
public fun TitleSession.rememberHandIn(): (SessionState, Input.Submit) -> Boolean {
    val miss by rememberUpdatedState(LocalAnswerMiss.current)
    val leads by rememberUpdatedState(LocalAnswerLead.current)
    return remember(this) {
        { frame, answer ->
            val lead = leads
            routeAnswer(frame, answer, miss) { input ->
                playMounted(frame, input, { frame.repliesIn?.let { lead(it) } }, {})
            }
        }
    }
}

/** Takes the number of the question, and gives what he hands in. */
public typealias Submission = (answer: (question: Int) -> Input.Submit?) -> Unit

/**
 * The way to answer the open question, for every page that asks once more whether he means it. The story may publish
 * meanwhile, and that takes nothing back: what he confirms goes to the story as it stands then. Only another question makes
 * it another way, so a page remembers its asking by it and never by the frame. Null while nothing is asked.
 *
 * When the story is in the middle of something, his yes waits for it. Otherwise it would be gone and nobody would tell him.
 */
@Composable
public fun TitleSession.rememberSubmission(frame: SessionState): Submission? {
    val question = frame.interaction?.index ?: return null
    val playback = frame.playback
    val handIn = rememberHandIn()
    val life = LocalLifecycleOwner.current
    return remember(this, question, playback, handIn, life) {
        { answer ->
            val asks = { now: SessionState -> now.playback == playback && now.interaction?.index == question }
            life.lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                state.first { now ->
                    !asks(now) || (now.decisionContext != null && took(now, answer(question), handIn))
                }
            }
        }
    }
}

/** False only when a newer frame overtook this one. What the story does not take at all is not tried again. */
private fun TitleSession.took(
    now: SessionState,
    answer: Input.Submit?,
    handIn: (SessionState, Input.Submit) -> Boolean,
): Boolean = answer == null || handIn(now, answer) || state.value === now
