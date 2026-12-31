package studio.engine.director

import studio.engine.session.CallState
import studio.engine.session.live
import studio.engine.vm.Emit
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.CallRole
import studio.script.model.SpeechProfile
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.CallScript

/** One call at a time. It follows what the player has seen, so a restore that follows the same items is on the same line. */
internal class CallTrack(
    title: TitlePack,
    pack: EpisodePack,
    pacing: PacingMath,
    clocks: ClockTrack,
    now: () -> Long,
) {
    private val cast = title.cast
    val book = CallBook(title, pack, SpeechProfile())
    val speech = CallSpeech(pack, book, pacing, clocks, now)
    private var place = START

    /** The phone on which all this happens. Null for a title that is one phone. */
    private var phone: PhoneId? = null
    private var saidMs = ZERO_MS
    private var call: CallScript? = null
    private var cameFrom: Ctx? = null
    private var refused: ContactId? = null

    var state: CallState = CallState.Idle
        private set

    /** What he did with the ringing phone in this step, when the story asked him. */
    var role: CallRole? = null

    /** A question on the line that says nothing about the ring. He sees it when he has taken the call. */
    var asksBehindTheRing = false

    /** The phone has rung long enough to be believed. */
    var rung = false

    /** The last thing on the screen was a call. It has taken its time already. */
    var freed = false
        private set

    /** The words of the call on the screen. */
    val script: CallScript? get() = call?.takeIf { state != CallState.Idle && book.hasWords(it) }

    /** Where its film is. */
    val piece: Int? get() = speech.piece?.takeIf { script != null }

    /** The person at the other end, while there is one, and the line to them. */
    private val other: ContactId? get() = state.live
    val line: Ctx? get() = other?.let { cast.lineTo(it, phone) }
    val waits: Boolean get() = state is CallState.Ringing || state is CallState.Dialing

    /** [at] is the instruction that brought the item, and null for what an answer brought. */
    fun reveal(
        context: Ctx,
        item: Item,
        pace: Pace,
        at: () -> Int?,
    ) {
        freed = false
        phone = book.phoneOf(context) ?: phone
        val event = callEvent(context, item)
        val with = book.onTheLine(context)
        when {
            event != null -> hear(event, at)
            waits && item.isHisChoice() && at() == null -> Unit
            with == null -> hush()
            else -> speak(with, item, pace, at())
        }
    }

    /** Whether this row is the call itself: it rings, or it closes the line on the screen. */
    fun isCall(
        context: Ctx,
        item: Item,
    ): Boolean {
        val event = callEvent(context, item) ?: return false
        val with = cast.eventContact(event) ?: return false
        return when (event.kind) {
            CALL_INCOMING -> state !is CallState.Connected
            CALL_DIALING -> book.onTheLine(context) != null
            else -> with == (other ?: refused)
        }
    }

    /** Whether the wait before this row was the rest of a sentence, or a whole call. */
    fun hasWaited(
        context: Ctx,
        item: Item,
    ): Boolean =
        if (item is Item.Bubble) {
            book.onTheLine(context) != null
        } else {
            isEnd(context, item) &&
                isCall(context, item)
        }

    /** An end without its call. It is only a line in a chat. */
    fun isStray(
        context: Ctx,
        item: Item,
    ): Boolean = isEnd(context, item) && !isCall(context, item)

    private fun isEnd(
        context: Ctx,
        item: Item,
    ): Boolean = callEvent(context, item)?.kind == CallScript.ENDED

    /** What an answer on the ringing screen brings does not wait for the chat. A message that comes back does. */
    fun isAnswer(
        item: Item,
        at: Int?,
    ): Boolean = at == null && (waits || role != null) && (item !is Item.Bubble || item.from == book.me)

    /** A voice on a line that nobody has rung yet. */
    fun ringIn(
        context: Ctx,
        at: Int?,
    ) {
        val with = book.onTheLine(context)
        if (with == null || other != null) return
        phone = book.phoneOf(context)
        open(book.at(at ?: place, with), at)
        state = ringing(with, video = call?.video != null)
    }

    private fun ringing(
        with: ContactId,
        video: Boolean,
    ) = CallState.Ringing(with, video, call?.let(book::hasWords) == true || book.lasts(place, with))

    /** The clock starts now, and her first word comes a moment later. A phone without an answer in the script rings on. */
    fun pickUp(): Boolean {
        val with = (state as? CallState.Ringing)?.takeIf { it.answers }?.from ?: return false
        state = CallState.Connected(with, ZERO_MS, null)
        speech.restart()
        return true
    }

    /** He comes on the line from another place, whoever has called whom. He may leave it, and come back from a third. */
    fun comes(
        from: Ctx?,
        to: Ctx?,
    ) {
        if (book.onTheLine(to) != null && book.onTheLine(from) == null) cameFrom = from
    }

    /** He has let it go. The line that says so belongs to this call and not to a chat he has to open. */
    fun refuse() {
        refused = other
        hush()
    }

    /** The story goes on somewhere else. A call that is open stays open, a ring has stopped. */
    fun hush() {
        if (state !is CallState.Connected) state = CallState.Idle
    }

    /** The call was laid down with its phone. Nobody hears it on the next one. A voice on the line rings there again. */
    fun layDown() {
        state = CallState.Idle
        role = null
        freed = false
        open(next = null, at = null)
    }

    /** The place he goes back to: where he was before, unless he has left the line himself. */
    fun free(focus: Ctx?): Ctx? {
        val closed = (state as? CallState.Ended)?.with?.let { cast.lineTo(it, phone) }
        state = CallState.Idle
        freed = true
        return if (focus == closed) cameFrom else focus
    }

    /** Passes the whole of a call that has a length and no words. True when [item] closes one. */
    fun lapse(
        context: Ctx,
        item: Item,
        overMs: Long,
    ): Boolean {
        val with = other ?: return false
        val seconds = silentSeconds(context, item) ?: return false
        state = CallState.Connected(with, ZERO_MS, null, seconds * SECOND_MS, overMs)
        return true
    }

    /** Whether the story comes to the end of a call that he has not taken yet. */
    fun asksHim(row: Emit.ItemAdded): Boolean =
        state is CallState.Ringing && silentSeconds(row.context, row.item) != null

    /** The length of the call on the screen, when it closes without a word. */
    private fun silentSeconds(
        context: Ctx,
        item: Item,
    ): Int? =
        callEvent(context, item)
            ?.takeIf { speech.voice == null && cast.eventContact(it) == other }
            ?.lengthAlone()

    private fun hear(
        event: SysEvent,
        at: () -> Int?,
    ) {
        val with = cast.eventContact(event)
        when (event.kind) {
            CALL_MISSED -> if (with == other) state = CallState.Idle else hush()
            CallScript.ENDED -> end(with, event)
            else -> ring(with, event, at())
        }
    }

    private fun ring(
        with: ContactId?,
        event: SysEvent,
        at: Int?,
    ) {
        // Where nobody speaks or rings, a dial is a line in a chat, as it was before there were calls.
        if (with == null || !book.speaks || state is CallState.Connected) return hush()
        val video = event.fields["kind"] == "video"
        open(at?.let { book.after(it, with) }, at)
        state = if (event.kind == CALL_DIALING) CallState.Dialing(with, video) else ringing(with, video)
    }

    private fun open(
        next: CallScript?,
        at: Int?,
    ) {
        call = next
        place = at ?: place
        saidMs = ZERO_MS
        rung = false
        refused = null
        speech.open(next)
    }

    private fun speak(
        with: ContactId,
        item: Item,
        pace: Pace,
        at: Int?,
    ) {
        if (state !is CallState.Connected && other != with) open(book.at(at ?: place, with), at)
        place = at ?: place
        speech.reach(at)
        val from = (state as? CallState.Connected)?.takeIf { it.with == with }?.reachesMs ?: ZERO_MS
        state = if (item is Item.Bubble) said(with, item, from, pace) else CallState.Connected(with, from, null)
    }

    private fun said(
        with: ContactId,
        line: Item.Bubble,
        from: Long,
        pace: Pace,
    ): CallState {
        saidMs += book.speechMs(line.body)
        val to = book.reaches(place, saidMs).coerceAtLeast(from)
        return CallState.Connected(with, from, line.from, to, speech.say(line, place, pace))
    }

    /** What the player chooses on a ringing phone neither answers it nor hangs up. Her voice does. */
    private fun Item.isHisChoice(): Boolean = this is Item.PlayerAction || (this as? Item.Bubble)?.from == book.me

    private fun callEvent(
        context: Ctx,
        item: Item,
    ): SysEvent? = (item as? Item.Pill)?.event?.takeIf { it.kind in CALL_EVENTS && !book.isOld(context) }

    private fun end(
        with: ContactId?,
        event: SysEvent,
    ) {
        if (waits && with != other) return
        if (with == null || with != other) return hush()
        state = CallState.Ended(with, CallScript.seconds(event), event.fields["note"])
    }

    private companion object {
        const val START = 0
        const val SECOND_MS = 1_000L
    }
}
