package studio.engine.director

import studio.engine.session.CallState
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.SpeechProfile
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript

/** One call at a time. It follows what the player has seen, so a restore that follows the same items is on the same line. */
internal class CallTrack(
    private val cast: Cast,
    pack: EpisodePack,
    private val pacing: PacingMath,
    speech: SpeechProfile = SpeechProfile(),
) {
    val book = CallBook(cast, pack, speech)
    private val me = cast.contacts.first { it.kind == ContactKind.ME }.id
    private var place = START
    private var saidMs = ZERO_MS
    private var call: CallScript? = null

    var state: CallState = CallState.Idle
        private set

    /** The words of the call on the screen. */
    val script: CallScript? get() = call?.takeIf { state != CallState.Idle && book.hasWords(it) }

    /** [at] is the instruction that brought the item, and null for what an answer brought. */
    fun reveal(
        context: Ctx,
        item: Item,
        pace: Pace,
        at: () -> Int?,
    ) {
        val event = (item as? Item.Pill)?.event?.takeIf { it.kind in CALL_EVENTS && !book.isOld(context) }
        val with = book.onTheLine(context)
        when {
            event != null -> hear(event, at)
            waits && item.isHisChoice() && at() == null -> Unit
            with == null -> leave()
            else -> speak(with, item, pace, at())
        }
    }

    private fun hear(
        event: SysEvent,
        at: () -> Int?,
    ) {
        val with = cast.eventContact(event)
        when (event.kind) {
            CALL_MISSED -> if (with == other) state = CallState.Idle else leave()
            CallScript.ENDED -> end(with, event)
            else -> ring(with, event, at())
        }
    }

    /** The person at the other end, while there is one. */
    private val other: ContactId?
        get() =
            when (val now = state) {
                is CallState.Ringing -> now.from
                is CallState.Dialing -> now.with
                is CallState.Connected -> now.with
                is CallState.Ended, CallState.Idle -> null
            }

    private val waits: Boolean get() = state is CallState.Ringing || state is CallState.Dialing

    /** The story goes on somewhere else. A call that is open stays open, a ring has stopped. */
    private fun leave() {
        if (state !is CallState.Connected) state = CallState.Idle
    }

    private fun ring(
        with: ContactId?,
        event: SysEvent,
        at: Int?,
    ) {
        // Where nobody speaks or rings, a dial is a line in a chat, as it was before there were calls.
        if (with == null || !book.speaks || state is CallState.Connected) return leave()
        val video = event.fields["kind"] == "video"
        state = if (event.kind == CALL_DIALING) CallState.Dialing(with, video) else CallState.Ringing(with, video)
        open(at?.let { book.after(it, with) }, at)
    }

    private fun open(
        next: CallScript?,
        at: Int?,
    ) {
        call = next
        place = at ?: place
        saidMs = ZERO_MS
    }

    private fun speak(
        with: ContactId,
        item: Item,
        pace: Pace,
        at: Int?,
    ) {
        if (state !is CallState.Connected && other != with) open(book.at(at ?: place, with), at)
        place = at ?: place
        val from = (state as? CallState.Connected)?.takeIf { it.with == with }?.reachesMs ?: ZERO_MS
        state = if (item is Item.Bubble) said(with, item, from, pace) else CallState.Connected(with, from, null)
    }

    private fun said(
        with: ContactId,
        line: Item.Bubble,
        from: Long,
        pace: Pace,
    ): CallState {
        val lasts = book.speechMs(line.body)
        saidMs += lasts
        val to = book.reaches(place, saidMs).coerceAtLeast(from)
        return CallState.Connected(with, from, line.from, to, pacing.scale(lasts, pace))
    }

    /** What the player chooses on a ringing phone neither answers it nor hangs up. Her voice does. */
    private fun Item.isHisChoice(): Boolean = this is Item.PlayerAction || (this as? Item.Bubble)?.from == me

    private fun end(
        with: ContactId?,
        event: SysEvent,
    ) {
        if (waits && with != other) return
        if (with == null || with != other) return leave()
        state = CallState.Ended(with, CallScript.seconds(event), event.fields["note"])
    }

    private companion object {
        const val START = 0
    }
}
