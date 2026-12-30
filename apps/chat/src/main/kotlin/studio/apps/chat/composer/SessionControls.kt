package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.apps.chat.live.ChatPlayback
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

internal enum class BodyAction { FINISH, HURRY }

internal fun DirectorState.bodyAction(
    owner: OpContext.InThread,
    onControl: Boolean,
): BodyAction? {
    if (onControl || !allowsControls(owner) || ready != null || draft != null) return null
    val active = composing
    return when {
        active != null -> BodyAction.FINISH.takeIf { mode == DirectorMode.REVEALING && active.context == owner }
        mode == DirectorMode.REVEALING || mode == DirectorMode.HOLDING -> BodyAction.HURRY
        else -> null
    }
}

/** Keep the exact publication used to draw a control. The session checks it again in its mailbox. */
@Stable
internal class SessionControls(
    private val playback: ChatPlayback,
    private val ui: CoroutineScope,
    private val resumed: () -> Boolean,
    private val nowMs: () -> Long,
) {
    private val session = playback.session

    /** Hurry only shortens arrival waits. A composing tap must finish against the same publication. */
    fun bodyTap(
        expected: SessionState,
        thread: ThreadId,
        onControl: Boolean,
    ): Boolean {
        val owner = OpContext.InThread(thread)
        if (expected !== session.state.value || !available(expected, owner)) return false
        return when (expected.director.bodyAction(owner, onControl)) {
            BodyAction.FINISH -> {
                send(expected, thread) {}
            }

            BodyAction.HURRY -> {
                session.intent(Intent.Hurry)
                true
            }

            null -> {
                false
            }
        }
    }

    fun send(
        expected: SessionState,
        thread: ThreadId,
        completed: (Boolean) -> Unit,
    ): Boolean {
        val owner = OpContext.InThread(thread)
        if (!available(expected, owner)) return false
        val screen = expected.director
        val allowed =
            when (screen.mode) {
                DirectorMode.REVEALING -> screen.composing?.context == owner
                DirectorMode.IDLE -> screen.ready?.context == owner
                else -> false
            }
        if (!allowed) return false
        session.playFrom(expected, Input.Send) { accepted, _ ->
            ui.launch { completed(accepted && visible(session.state.value, owner)) }
        }
        return true
    }

    /** What is drawn asks only the frame that is drawn. The story may be ahead of it and is asked at the touch. */
    fun project(
        expected: SessionState,
        request: BottomRequest,
        routedThread: ThreadId?,
        onConfirmed: (ChosenLine) -> Unit = {},
    ): ProjectedBottom {
        val owner = OpContext.InThread(request.thread)
        val scope = request.directorScope(expected.director, routedThread)
        val drawn = expected.interaction.takeIf { visible(expected, owner) }
        return request.projectTray(scope, { drawn }) { prompt, labels ->
            OptionTray.deferred(request.thread, labels) { index, _, done ->
                if (!available(expected, owner)) return@deferred false
                val choice = Input.Choose(prompt.index, prompt.options[index].index)
                session.playFrom(expected, choice) { accepted, body ->
                    ui.launch {
                        val reveal = accepted && visible(session.state.value, owner)
                        val time = nowMs()
                        done(if (reveal) ConfirmedReply(body) else null, time)
                        if (reveal) onConfirmed(ChosenLine(index, body?.let(ComposerState::Ready), time))
                    }
                }
                true
            }
        }
    }

    private fun available(
        expected: SessionState,
        owner: OpContext.InThread,
    ): Boolean {
        val current = session.state.value
        return current.view === expected.view && current.director.mode == expected.director.mode &&
            visible(expected, owner) && visible(current, owner)
    }

    private fun visible(
        state: SessionState,
        owner: OpContext.InThread,
    ): Boolean = ui.isActive && resumed() && playback.owns(state) && state.director.allowsControls(owner)
}

@Composable
internal fun rememberSessionControls(playback: ChatPlayback): SessionControls {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    return remember(playback, scope, lifecycle) {
        SessionControls(
            playback,
            scope,
            { lifecycle.currentState == Lifecycle.State.RESUMED },
            SystemClock::uptimeMillis,
        )
    }
}

/** Something that is made once and stands. Nothing is no thing: it is asked for again at the next look. */
internal class Kept<T : Any> {
    var made: T? = null
}

/**
 * What stands under the conversation. It is made once and stands, for the tray knows what he has chosen, and it stays
 * while the page sleeps, so that nothing jumps. Everything it asks is a key: the frame that is drawn, never the story
 * itself. "Nothing" is not kept: after "Continue" the story stands still, and no later frame would ask again.
 */
@Composable
internal fun LiveSending.rememberBottom(
    state: SessionState,
    request: BottomRequest,
): ProjectedBottom {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val open = request.directorScope(state.director, thread).priorRevealed
    val kept = remember(this, request, state.view, playback.owns(state), open) { Kept<ProjectedBottom>() }
    kept.made?.let { return it }
    if (lifecycle != Lifecycle.State.RESUMED) return ProjectedBottom(request)
    return project(state, request).also { if (it.request.interaction != null) kept.made = it }
}
