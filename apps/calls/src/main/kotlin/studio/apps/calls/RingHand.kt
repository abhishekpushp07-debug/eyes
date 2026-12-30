package studio.apps.calls

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.engine.query.OptionView
import studio.script.model.CallRole
import kotlin.math.absoluteValue

/** One thing the story lets him do. Without an [option] nothing is decided: the story waits until somebody picks up. */
internal data class RingAct(
    val role: CallRole,
    val option: OptionView? = null,
)

/** What stands behind each control. Nothing: it is drawn, and does not give. */
internal data class RingOffer(
    val question: Int? = null,
    val answer: RingAct? = null,
    val decline: RingAct? = null,
    val messages: List<RingAct> = emptyList(),
) {
    fun at(role: CallRole): RingAct? =
        when (role) {
            CallRole.Answer -> answer
            CallRole.Decline -> decline
            CallRole.Message -> messages.firstOrNull()
            CallRole.RingOut -> null
        }
}

/**
 * Every decision about a ringing phone, without a screen. A ring is taken once. What the story does not offer says so and
 * sends nothing. Places on the rail go from 1, the word above, to -1, the word below.
 */
internal class RingHand(
    private val cue: (String) -> Unit,
    private val send: (RingAct, (Boolean) -> Unit) -> Unit,
) {
    /** [lines] stand in the open sheet. [refused] counts, so that a second try shakes again. */
    data class Face(
        val taken: CallRole? = null,
        val lines: List<RingAct> = emptyList(),
        val refused: Refusal? = null,
    )

    data class Refusal(
        val role: CallRole,
        val times: Int,
    )

    private val shown = MutableStateFlow(Face())
    private var offer = RingOffer()
    private var awake = false
    private var held = false
    private var over: CallRole? = null
    val face: StateFlow<Face> = shown.asStateFlow()

    /** Where the handle stands when no thumb holds it. */
    val rest: Float
        get() =
            when (shown.value.taken) {
                CallRole.Answer -> TOP
                CallRole.Decline -> -TOP
                CallRole.Message, CallRole.RingOut, null -> MIDDLE
            }

    /** The same person may ring again at once. A new question frees the hand, the end of one does not. */
    fun offer(next: RingOffer) {
        val again = next.question != null && next.question != offer.question
        val gone = next.messages != offer.messages
        offer = next
        if (again) {
            held = false
            shown.value = Face()
        } else if (gone) {
            close()
        }
    }

    /** A ring falls over whatever is open. A tap that was meant for a chat must not take a call. */
    fun wake() {
        awake = true
    }

    fun press(role: CallRole) {
        if (!awake || shown.value.taken != null) return
        val act = offer.at(role)
        when {
            act == null -> refuse(role)
            role == CallRole.Message -> shown.update { it.copy(lines = offer.messages) }
            else -> take(act)
        }
    }

    /** A line in the open sheet. */
    fun say(line: RingAct) {
        if (line in shown.value.lines) take(line)
    }

    /** He lets it ring out. Only where no clock does it for him. */
    fun letPass(done: (Boolean) -> Unit) {
        if (awake && shown.value.taken == null) send(RingAct(CallRole.RingOut), done) else done(false)
    }

    /** Whoever taps the receiver itself decides nothing. He is shown that it moves, when this is true. */
    fun nudge(): Boolean = (awake && shown.value.taken == null).also { if (it) cue(CLICK) }

    fun close() = shown.update { it.copy(lines = emptyList()) }

    /** A thumb that was already moving when it began to ring came down for something else. */
    fun grip() {
        held = awake
    }

    /** The thumb is at [place]. Returns where the handle is: all the way with it, or only a part. */
    fun drag(place: Float): Float {
        if (!held || shown.value.taken != null) return rest
        val end = end(place)
        val offered = offer.at(side(place)) != null
        if (end != null && end != over && offered) cue(CLICK)
        over = end
        return place.coerceIn(-TOP, TOP) * if (offered) TOP else GIVE
    }

    /** Lets go at [place]. A quick flick, in ways per second, carries the handle a little further. */
    fun release(
        place: Float,
        speed: Float,
    ) {
        over = null
        if (held) end(place + speed * CARRY_SEC)?.takeIf { it == side(place) }?.let(::press)
        held = false
    }

    private fun side(place: Float) = if (place > MIDDLE) CallRole.Answer else CallRole.Decline

    private fun end(place: Float) = side(place).takeIf { place.absoluteValue >= ENOUGH }

    private fun take(act: RingAct) {
        shown.value = Face(taken = act.role)
        cue(if (act.role == CallRole.Answer) ANSWERED else SENT)
        send(act) { accepted -> if (!accepted) shown.value = Face() }
    }

    private fun refuse(role: CallRole) {
        cue(REFUSED)
        shown.update { it.copy(refused = Refusal(role, (it.refused?.times ?: NEVER).inc())) }
    }

    private companion object {
        const val TOP = 1f
        const val MIDDLE = 0f
        const val ENOUGH = 0.6f
        const val GIVE = 0.3f
        const val CARRY_SEC = 0.1f
        const val NEVER = 0

        // Touch tokens of the phone's cue router.
        const val CLICK = "tick"
        const val ANSWERED = "confirm"
        const val SENT = "soft"
        const val REFUSED = "reject"
    }
}
