package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import studio.engine.session.SessionState
import studio.engine.session.TitleSession

/** Takes what he does once the story waits for him. False when a newer frame overtook the one it was given. */
public typealias Yes = (act: (now: SessionState) -> Boolean) -> Unit

/**
 * His yes to the open question. When the story is in the middle of something, it waits for it: otherwise it would be gone and
 * nobody would tell him. A second yes takes the place of one that still waits. No yes ever goes to another question.
 */
@Composable
public fun TitleSession.rememberYes(
    playback: Long,
    question: Int?,
): Yes? {
    if (question == null) return null
    val life = LocalLifecycleOwner.current
    return remember(this, question, playback, life) {
        var waiting: Job? = null
        { act ->
            waiting?.cancel()
            waiting =
                life.lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    state.first { now ->
                        val over = now.playback != playback || !now.stillAsks(question)
                        over || (now.decisionContext != null && (act(now) || state.value === now))
                    }
                }
        }
    }
}

/**
 * What the story [takes] for the open question, in every frame that a page draws. While it tells something, while he is away
 * and when a frame is overtaken before it is drawn it takes nothing, and that is no answer: its last word stands as long as
 * the question is open, so the page goes on asking him. [takes] is kept from the first time.
 */
@Composable
public fun <T : Any> TitleSession.rememberAsked(
    frame: SessionState,
    takes: TitleSession.(SessionState) -> T?,
): T? = remember(this) { LastWord(this, takes) }.at(frame)

/** The same for a page that has no other use for the frames, and is drawn anew only when that word changes. */
@Composable
public fun <T : Any> TitleSession.rememberAsked(takes: TitleSession.(SessionState) -> T?): T? {
    val last = remember(this) { LastWord(this, takes) }
    val words = remember(last) { state.map(last::at).distinctUntilChanged() }
    val word by words.collectAsState(remember(last) { last.at(state.value) })
    return word
}

/** Lives in the thread of the screen, like the page that asks it. */
private class LastWord<T : Any>(
    private val session: TitleSession,
    private val takes: TitleSession.(SessionState) -> T?,
) {
    private var asked: SessionState? = null
    private var word: T? = null

    fun at(frame: SessionState): T? {
        val now = session.takes(frame)
        val listens = frame.decisionContext != null && session.state.value === frame
        if (now != null || listens || !frame.asksLike(asked)) {
            word = now
            asked = frame
        }
        return word
    }
}

private fun SessionState.asksLike(then: SessionState?): Boolean {
    val question = then?.interaction?.index ?: return false
    return playback == then.playback && stillAsks(question)
}
