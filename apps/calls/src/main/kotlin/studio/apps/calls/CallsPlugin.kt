package studio.apps.calls

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.apps.calls.sound.rememberCallSound
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.session.callLine
import studio.engine.vm.Input
import studio.script.model.CallRole
import studio.script.model.pack.TitlePack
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
        val lines = remember(owner, title) { owner.state.map { it.phone(title) }.distinctUntilChanged() }
        val now by lines.collectAsState(remember(owner, title) { owner.state.value.phone(title) })
        val rounds = rememberCallSound(now.call, host::cue)
        val look = CallLook(rounds, (host.services as? ImageServices)?.images, film)
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
            now.ring?.let { rings(host, it, look.takeIf { open }, leave) }
            now.talk?.let { talks(host, it, look.takeIf { open }, leave) }
        }
    }

    /** Without a [look] it is small: what he has done with the call is kept, and nothing is drawn. */
    @Composable
    private fun rings(
        host: AppPluginHost,
        ring: Ring,
        look: CallLook?,
        leave: () -> Unit,
    ) {
        val hand = remember(owner, host, ring.caller) { RingHand(host::cue) { act, done -> act.play(host, done) } }
        SideEffect { hand.offer(ring.offer) }
        if (look != null) incomingCall(ring, hand, look, leave)
    }

    @Composable
    private fun talks(
        host: AppPluginHost,
        talk: Talk,
        look: CallLook?,
        leave: () -> Unit,
    ) {
        val hand = remember(owner, host, talk.caller) { TalkHand(host::cue) { act, done -> act.play(host, done) } }
        val time = remember(owner, talk.caller) { TalkClock(talk.time) }
        SideEffect { hand.turn(talk.turn) }
        LaunchedEffect(time, talk.time) { time.run(talk.time) }
        if (look != null) openCall(talk, hand, time, look, leave)
    }

    /** Without a choice, to look at the line is to take the call. A choice opens it by itself. */
    private fun RingAct.play(
        host: AppPluginHost,
        done: (Boolean) -> Unit,
    ) {
        val frame = owner.state.value
        val question = frame.interaction?.index
        val line = frame.callLine
        when {
            role == CallRole.RingOut -> {
                owner.letPass(frame, done)
            }

            option != null && question != null -> {
                owner.playFrom(frame, Input.Choose(question, option.index)) { accepted, _ -> done(accepted) }
            }

            option == null && line != null -> {
                host.intent(Intent.Focus(line))
                done(true)
            }

            else -> {
                done(false)
            }
        }
    }

    private fun TalkAct.play(
        host: AppPluginHost,
        done: (Boolean) -> Unit,
    ) {
        val input =
            when (this) {
                TalkAct.GoOn -> return host.intent(Intent.Hurry)
                TalkAct.LetPass -> return owner.letPass(owner.state.value, done)
                TalkAct.Say -> Input.Send
                is TalkAct.Choose -> Input.Choose(question, option)
                is TalkAct.Show -> Input.Present(question, pin)
            }
        owner.playFrom(owner.state.value, input) { accepted, _ -> done(accepted) }
    }
}

/** What the phone is doing, read from one frame, so that nothing is empty between the ring and the first word. */
private data class Line(
    val call: CallState,
    val ring: Ring?,
    val talk: Talk?,
)

private fun SessionState.phone(title: TitlePack) = Line(call, ring(title), talk(title))
