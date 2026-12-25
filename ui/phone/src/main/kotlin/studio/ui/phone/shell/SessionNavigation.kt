package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChangedBy
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.Log
import studio.kernel.LogEvent
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

internal fun DirectorState.awaitingInput(context: Ctx): Boolean =
    mode == DirectorMode.WAITING_FOCUS && focus != context &&
        notices.any { it.context == context && it.seq == null && it.sender == null }

/** Wait for the actor to unlock or release the current scene before mounting the destination. */
@Stable
internal class SessionNavigation<R>(
    private val controller: ShellController<R>,
    private val owner: TitleSession,
    private val chats: Set<ThreadId> = emptySet(),
    private val route: (Ctx) -> PhoneRoute.App<R>?,
) {
    private val playback = owner.state.value.playback
    private var pending: (() -> Unit)? = null

    fun open(context: Ctx) {
        val target = route(context)
        if (target == null) {
            Log.w { LogEvent.PLUGIN_APP_UNAVAILABLE }
            return home()
        }
        open(context, target, answers = true)
    }

    /**
     * Whoever leads the player into a chat does what its row in the list does: the waiting action comes first,
     * then the page. Both go through the session's one mailbox, so the page cannot overtake the action.
     * A group answers on its information page and not when it opens.
     */
    fun answer(thread: ThreadId?) {
        if (thread == null || thread !in chats) return
        val frame = owner.state.value
        val prompt = frame.interaction ?: return
        val target = Target.Thread(thread)
        if (prompt.present != Presentation.ACTION || target !in prompt.actTargets) return
        if (frame.playback == playback && frame.decisionContext != null) {
            owner.playFrom(frame, Input.Act(target)) { _, _ -> }
        }
    }

    private fun open(
        context: Ctx,
        target: PhoneRoute.App<R>,
        answers: Boolean = false,
    ) {
        request(context) {
            if (answers) answer((context as? OpContext.InThread)?.id)
            val parent = if (context is OpContext.InThread) route(OpContext.InApp(target.app)) else null
            if (parent != null && parent.app == target.app && parent != target) {
                controller.openChild(parent, target.route)
            } else {
                controller.dispatch(PhoneAction.OpenApp(target.app, target.route))
            }
        }
    }

    fun followChoice(context: Ctx) {
        val target = route(context) ?: return
        val current = owner.state.value
        if (current.playback != playback || current.status != SessionStatus.PLAYING) return
        if (current.director.locked || current.director.scene != null || controller.state.current == target) return
        open(context, target)
    }

    fun home() = request { controller.dispatch(PhoneAction.Home) }

    fun focus(context: Ctx?) {
        val current = owner.state.value
        if (current.playback == playback && current.status == SessionStatus.PLAYING) owner.intent(Intent.Focus(context))
    }

    private fun request(
        context: Ctx? = null,
        destination: () -> Unit,
    ) {
        if (pending != null) return
        val frame = owner.state.value
        if (frame.director.scene != null) {
            if (context == null || controller.state.modal != null || !frame.director.awaitingInput(context)) return
            pending = destination
            focus(context)
        } else {
            pending = destination
            update(frame)
        }
    }

    /** A dialog and its destination can become available in the same actor frame. */
    fun beforeModal() {
        if (pending != null) update(owner.state.value)
    }

    fun update(frame: SessionState) {
        val stopped = frame.status != SessionStatus.PLAYING && frame.director.ending == null
        if (frame.playback != playback || stopped) {
            pending = null
            controller.dispatch(PhoneAction.Lock)
            return
        }
        controller.synchronize(frame)
        if (frame.director.locked || frame.director.scene != null) return
        val action = pending ?: return
        pending = null
        action()
    }
}

/** Mount one owner above both predictive-back pages. Do not collect typing or receipt ticks in the shell. */
@Composable
internal fun <R> bindNavigation(
    binding: PhoneSession,
    controller: ShellController<R>,
    navigation: SessionNavigation<R>,
    thread: (AppId, R) -> ThreadId?,
    opening: () -> Float,
) {
    val session = binding.owner
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val resolver = rememberUpdatedState(thread)
    val reporter =
        remember(navigation) { phoneFocusReporter<R>({ app, row -> resolver.value(app, row) }, navigation::focus) }
    LaunchedEffect(lifecycle, session, navigation) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            session.state
                .distinctUntilChangedBy {
                    Visibility(
                        it.playback,
                        it.status,
                        it.director.locked,
                        it.director.scene?.place,
                    )
                }.collect(navigation::update)
        }
    }
    reportPhoneFocus(reporter, { controller.state }, opening)
}

private data class Visibility(
    val playback: Long,
    val status: SessionStatus,
    val locked: Boolean,
    val scene: PlaceId?,
)
