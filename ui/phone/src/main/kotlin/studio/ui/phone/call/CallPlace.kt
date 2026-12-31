package studio.ui.phone.call

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.session.callLine
import studio.engine.session.callWith
import studio.engine.world.Ctx
import studio.kernel.ContactId

/** The phone under a call asks it where its banners go. Null: this phone has no calls. */
internal val LocalCallPlace = compositionLocalOf<CallPlace?> { null }

/** Who stands in the chip. [asks]: nobody is on the line yet, the story waits for him to call. */
internal data class SmallCall(
    val who: ContactId,
    val asks: Boolean = false,
)

/**
 * Where the call is: in front of everything, or small. It follows the session and never the other way round, so a call
 * that is made small answers nothing. But nobody speaks to an empty room: whoever leaves an open line is at the page
 * underneath for the story as well, which says so itself, and whoever comes back is on the line again.
 */
@Stable
internal class CallPlace(
    private val owner: TitleSession,
) {
    var open by mutableStateOf(false)
        private set

    /** The end of a story and the page about the last evening are no place for a call, and it does not ring there. */
    var heard by mutableStateOf(owner.state.value.hasRoomForCalls)
        private set
    var small by mutableStateOf<SmallCall?>(null)
        private set
    private var within by mutableStateOf<ContactId?>(null)

    /** What he is asked while somebody is on the line. */
    var asked by mutableStateOf<InteractionView?>(null)
        private set

    /** Who rings has the glass alone, as on every phone. A banner about something else would lie over the name. */
    var rings by mutableStateOf(false)
        private set

    /** The question for which he has put the call down. He is on the line all the time, and it comes back when that is done. */
    private var errand by mutableStateOf<Int?>(null)

    /** Whatever page of the phone lies in front of him, he looks at it for her and is on the line. */
    val keeps: Boolean get() = errand != null

    /** For a page: how to call this person. The story decides whom, and a call that is small is come back to. */
    val calling: (ContactId) -> (() -> Unit)? = { who -> if (who == within) ::back else null }
    private var last = OnLine()
    private var alerts by mutableStateOf<Alerts?>(null)

    /** Every frame of the session while the phone is in the hand. */
    fun follow(frame: SessionState) {
        heard = frame.hasRoomForCalls
        val now = if (heard) OnLine(frame) else OnLine()
        asked = frame.interaction.takeIf { now.call is CallState.Connected }
        val done = errand != null && errand != asked?.index
        if (done) errand = null
        open = errand == null && now.opens(last, open, back = done)
        last = now
        rings = now.call is CallState.Ringing
        within = now.who
        small = now.small.takeIf { heard && !open }
        if (open || errand != null) now.line?.takeIf { !now.there && frame.needsHim }?.let(::holds)
    }

    /** The phone underneath reports its own page when it wakes up. He is still on the line. */
    private fun holds(line: Ctx) = owner.intent(Intent.Focus(line))

    /** Ringing, waiting or in the middle of a call: it goes on being there, and says nothing to an empty room. */
    fun leave() {
        if (!open) return
        open = false
        small = OnLine(owner.state.value).small
    }

    /** Somebody on the line wants him to look at something. */
    fun leaveFor(question: InteractionView) {
        if (!open) return
        errand = question.index
        leave()
    }

    /** A tap on the chip never answers: a phone that rings is only looked at again. */
    fun back() {
        val frame = owner.state.value
        val line = frame.callLine
        errand = null
        open = frame.call != CallState.Idle
        if (open) small = null
        if (line != null && (frame.call == CallState.Idle || frame.needsHim)) {
            owner.intent(Intent.Focus(line))
        }
    }

    @Composable
    fun lift(content: @Composable () -> Unit) {
        val look = currentCompositionLocalContext
        SideEffect { alerts = Alerts(look, content) }
    }

    @Composable
    fun Alerts() {
        val now = alerts?.takeUnless { rings } ?: return
        CompositionLocalProvider(now.look) { now.content() }
    }

    private class Alerts(
        val look: CompositionLocalContext,
        val content: @Composable () -> Unit,
    )
}

private val nothing: @Composable () -> Unit = {}

/** The banners of the phone come up over the call while it is in front. */
@Composable
internal fun CallPlace?.over(banners: @Composable () -> Unit): @Composable () -> Unit {
    if (this == null) return banners
    lift(banners)
    return if (open) nothing else banners
}

/** Whoever follows a banner leaves the call for it. */
internal fun CallPlace?.leaving(go: (Ctx) -> Unit): (Ctx) -> Unit =
    { context ->
        this?.leave()
        go(context)
    }

/** The call in one frame. [there]: he is on the line. [tired]: it has waited for him so long that it gives up the screen. */
private class OnLine(
    val call: CallState = CallState.Idle,
    val line: Ctx? = null,
    val there: Boolean = false,
    val tired: Boolean = false,
    val who: ContactId? = null,
) {
    /** Nobody is on the line and the story waits for him to call: it says so once it has waited long enough. */
    val small: SmallCall? =
        who?.takeIf { if (call == CallState.Idle) tired else call !is CallState.Ended }?.let {
            SmallCall(it, asks = call == CallState.Idle)
        }

    constructor(frame: SessionState) : this(
        frame.call,
        frame.callLine,
        frame.callLine.let { it != null && it == frame.director.focus },
        frame.callLine.let { it != null && it == frame.director.nudge?.context },
        frame.callWith,
    )

    /** It comes to the front by itself when it begins, when he takes it and when he is [back]. Then it is his. */
    fun opens(
        before: OnLine,
        open: Boolean,
        back: Boolean,
    ): Boolean =
        when {
            call == CallState.Idle -> false
            back || before.call == CallState.Idle || (there && !before.there) -> true
            call is CallState.Ringing && tired && !before.tired -> false
            else -> open
        }
}

/** Somebody talks on the line, or picks up when he has called: whoever calls has the phone in his hand. */
private val SessionState.needsHim: Boolean
    get() = call is CallState.Connected || (call is CallState.Dialing && director.mode == DirectorMode.WAITING_FOCUS)

private val SessionState.hasRoomForCalls: Boolean
    get() = status == SessionStatus.PLAYING && restoredRecap == null && director.ending == null
