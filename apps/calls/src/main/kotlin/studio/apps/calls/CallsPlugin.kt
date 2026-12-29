package studio.apps.calls

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.apps.calls.sound.rememberCallSound
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.session.callScript
import studio.engine.vm.Input
import studio.script.model.CallRole
import studio.script.model.ir.OpContext
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.ImageServices

/** The call over everything that is open. It shows what the story says and passes on what the player does. */
@Stable
public class CallsPlugin(
    private val owner: TitleSession,
) {
    /**
     * [open]: the room is in front. Otherwise it is small, and the ring goes on in sound. [film] fills the room behind the
     * words. [leave] asks to make the room small; nobody is refused by it.
     */
    @Composable
    @Suppress("ktlint:standard:function-naming") // Call is the public Compose slot contract.
    public fun Call(
        host: AppPluginHost,
        open: Boolean,
        film: (@Composable BoxScope.() -> Unit)? = null,
        leave: () -> Unit,
    ) {
        val title = host.title
        val rings = remember(owner, title) { owner.state.map { it.ring(title) }.distinctUntilChanged() }
        val ring by rings.collectAsState(remember(owner, title) { owner.state.value.ring(title) })
        val calls = remember(owner) { owner.state.map { it.call }.distinctUntilChanged() }
        val call by calls.collectAsState(remember(owner) { owner.state.value.call })
        val rounds = rememberCallSound(call, host::cue)
        val now = ring ?: return
        val hand = remember(owner, host, now.caller) { RingHand(host::cue) { act, done -> act.play(host, done) } }
        SideEffect { hand.offer(now.offer) }
        if (!open) return
        val look = CallLook((host.services as? ImageServices)?.images, film)
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) { incomingCall(now, hand, rounds, look, leave) }
    }

    /** Whoever answers is on the line at once: the story waits for the call to be in front, as it waits for a chat. */
    private fun RingAct.play(
        host: AppPluginHost,
        done: (Boolean) -> Unit,
    ) {
        val frame = owner.state.value
        val question = frame.interaction?.index
        val pickUp = {
            val line =
                owner.state.value.callScript
                    ?.call
                    ?.thread
            if (role == CallRole.Answer && line != null) host.intent(Intent.Focus(OpContext.InThread(line)))
        }
        if (option == null) {
            pickUp()
            done(true)
        } else if (question == null) {
            done(false)
        } else {
            owner.playFrom(frame, Input.Choose(question, option.index)) { accepted, _ ->
                if (accepted) pickUp()
                done(accepted)
            }
        }
    }
}
