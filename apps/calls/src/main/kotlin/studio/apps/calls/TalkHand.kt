package studio.apps.calls

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.kernel.PinId

/** What stands under every call. Only the last one can ever do something, and only when the story lets him hang up. */
internal enum class CallKey { Mute, Keypad, Speaker, End }

internal sealed interface TalkAct {
    /** He has heard enough of this line. */
    data object GoOn : TalkAct

    data object Say : TalkAct

    /** He says nothing, where no clock says it for him. */
    data object LetPass : TalkAct

    data class Choose(
        val question: Int,
        val option: Int,
    ) : TalkAct

    data class Show(
        val question: Int,
        val pin: PinId,
    ) : TalkAct
}

/** Every decision of an open call. It knows no screen. */
internal class TalkHand(
    private val cue: (String) -> Unit,
    private val send: (TalkAct, (Boolean) -> Unit) -> Unit,
) {
    /** [given]: he has answered this turn. [earlier]: he reads what was said before. [refused] counts, to shake again. */
    data class Face(
        val turn: Turn? = null,
        val given: Boolean = false,
        val earlier: Boolean = false,
        val refused: Refusal? = null,
    )

    data class Refusal(
        val key: CallKey,
        val times: Int,
    )

    private val shown = MutableStateFlow(Face())
    private var awake = false
    val face: StateFlow<Face> = shown.asStateFlow()
    val things = ThingHand(cue, ::show)

    /** A tap that was meant for her last line must not take the first of his answers: a new turn is deaf at first. */
    fun turn(next: Turn?) {
        if (next == shown.value.turn) return
        awake = false
        things.drop()
        shown.update { it.copy(turn = next, given = false) }
    }

    fun wake() {
        awake = true
    }

    fun goOn() {
        if (shown.value.turn == null || shown.value.given) send(TalkAct.GoOn) {}
    }

    fun say() {
        if (shown.value.turn is Turn.Say) give(TalkAct.Say)
    }

    fun choose(option: Int) {
        val asked = shown.value.turn as? Turn.Choose ?: return
        if (asked.options.any { it.index == option }) give(TalkAct.Choose(asked.question, option))
    }

    /** Nothing is answered with it, so he may [go] and come back as often as he likes. */
    fun look(go: () -> Unit) {
        if (awake && shown.value.turn is Turn.Look) go()
    }

    fun letPass(done: (Boolean) -> Unit) = give(TalkAct.LetPass, done)

    private fun show(pin: PinId) {
        val asked = shown.value.turn as? Turn.Show ?: return
        if (asked.things.any { it.pin == pin && !it.shown }) give(TalkAct.Show(asked.question, pin))
    }

    fun press(key: CallKey) {
        val asked = shown.value.turn as? Turn.Choose
        val hangUp = asked?.hangUp?.takeIf { key == CallKey.End }
        if (hangUp != null) return choose(hangUp.index)
        cue(REFUSED)
        shown.update { it.copy(refused = Refusal(key, (it.refused?.times ?: NEVER).inc())) }
    }

    fun read(earlier: Boolean) {
        shown.update { it.copy(earlier = earlier) }
    }

    private fun give(
        act: TalkAct,
        done: (Boolean) -> Unit = {},
    ) {
        if (!awake || shown.value.given) return done(false)
        shown.update { it.copy(given = true) }
        cue(SENT)
        send(act) { accepted ->
            if (!accepted) shown.update { it.copy(given = false) }
            done(accepted)
        }
    }

    private companion object {
        const val NEVER = 0

        // The names of the phone's own cues.
        const val SENT = "soft"
        const val REFUSED = "reject"
    }
}
