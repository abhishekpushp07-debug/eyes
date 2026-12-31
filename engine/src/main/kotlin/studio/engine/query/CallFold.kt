package studio.engine.query

import studio.engine.director.CALL_DIALING
import studio.engine.director.CALL_INCOMING
import studio.engine.director.CALL_MISSED
import studio.engine.director.RevealedWorld
import studio.engine.session.call
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.CallRole
import studio.script.model.ThreadDef
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript

/** One pass over the rows as they came, whatever was on the screen. */
internal class CallFold(
    private val view: RevealedWorld,
    private val phone: PhoneId?,
) {
    val calls = mutableListOf<CallLog.Entry>()
    var open: Int? = null
        private set

    /** He was asked and did not take the open ring. Then its end changes nothing: only a voice on the line does. */
    private var letGo = false

    /**
     * Rings that he did not take and that no line has told of yet. Somebody else may have rung since. One that he
     * refused is over with the next call: a line behind that one tells of another ring.
     */
    private val untold = mutableListOf<Int>()
    private val ops = view.pack?.ops.orEmpty()
    private val scripts by lazy { view.pack?.let { CallScript.of(view.raw.cast, it) }.orEmpty() }

    fun read(
        item: Item,
        line: ThreadDef?,
    ) {
        val event = (item as? Item.Pill)?.event
        when (event?.kind) {
            CALL_MISSED -> {
                miss(item, event)
            }

            CALL_INCOMING -> {
                ring(item, event)
            }

            CALL_DIALING -> {
                open = add(item, event, CallLog.Way.NoAnswer)
            }

            CallScript.ENDED -> {
                end(item, event)
            }

            else -> {
                if (item is Item.Bubble && line != null) {
                    open = connect(item, SysEvent("", mapOf("who" to line.title)), line.members.singleOrNull())
                }
            }
        }
    }

    private fun ring(
        item: Item,
        event: SysEvent,
    ) {
        val asked = question(event)
        val role = asked?.let(::role)
        val way =
            when (role) {
                // He has the phone at his ear, whether or not the story writes a word behind it.
                CallRole.Answer -> CallLog.Way.Answered

                CallRole.Decline, CallRole.Message -> CallLog.Way.Declined

                CallRole.RingOut, null -> CallLog.Way.Missed
            }
        open = add(item, event, way)
        letGo = asked != null && role != CallRole.Answer
        untold.add(calls.lastIndex)
    }

    private fun contact(event: SysEvent): ContactId? =
        view.raw.cast
            .resolve(who(event))
            ?.id

    /** The call that this row goes on with. Whoever else was on the phone before is gone: his call is over as it stands. */
    private fun openWith(
        contact: ContactId?,
        event: SysEvent,
    ): Int? = open?.takeIf { calls[it].isWith(contact, event) }

    private fun CallLog.Entry.isWith(
        contact: ContactId?,
        event: SysEvent,
    ): Boolean = this.contact == contact && (contact != null || who == who(event))

    private fun who(event: SysEvent): String = event.fields["who"] ?: event.fields["who2"].orEmpty()

    private fun add(
        item: Item,
        event: SysEvent,
        way: CallLog.Way,
        contact: ContactId? = contact(event),
    ): Int {
        if (event.kind != CALL_MISSED) untold.removeAll { calls[it].way == CallLog.Way.Declined }
        val rows = item.seq..item.seq
        val video = event.fields["kind"] == "video"
        val (episode, who, times) = Triple(view.raw.episode.episode, who(event), times(event))
        calls.add(CallLog.Entry(episode, rows, who, contact, item.at, way, times, video = video, phone = phone))
        return calls.lastIndex
    }

    private fun times(event: SysEvent): Int = event.fields["n"]?.toIntOrNull()?.coerceAtLeast(ONCE) ?: ONCE

    /**
     * A ring that he has heard and the line which says that he missed it are one call. A line that counts tells of so
     * many rings, the last ones, and of what he has not heard besides. Who rings in vain ends no other.
     */
    private fun miss(
        item: Item,
        event: SysEvent,
    ) {
        val his = untold.filter { calls[it].way in untaken && calls[it].isWith(contact(event), event) }
        val told = his.takeLast(times(event))
        val last = told.lastOrNull()
        if (last == null) {
            add(item, event, CallLog.Way.Missed)
        } else {
            val call = calls[last].to(item)
            val times = times(event) - told.size + ONCE
            calls[last] = if (call.way == CallLog.Way.Missed) call.copy(times = times) else call
            untold.removeAll(told)
            if (open == last) open = null
        }
    }

    /** Somebody speaks, or it is over: then somebody took it. */
    private fun connect(
        item: Item,
        event: SysEvent,
        contact: ContactId? = contact(event),
    ): Int {
        val index = openWith(contact, event) ?: add(item, event, CallLog.Way.Answered, contact)
        val call = calls[index]
        val placed = call.way == CallLog.Way.NoAnswer || call.way == CallLog.Way.Placed
        val way = if (placed) CallLog.Way.Placed else CallLog.Way.Answered
        calls[index] = call.to(item).copy(way = way)
        return index
    }

    private fun end(
        item: Item,
        event: SysEvent,
    ) {
        val refused = openWith(contact(event), event)?.takeIf { letGo && calls[it].way in untaken }
        if (refused == null) {
            val index = connect(item, event)
            val at = at(event)
            val kept = scripts.firstOrNull { it.kept && at in it.opensAt..it.endsAt }
            calls[index] = calls[index].copy(seconds = CallScript.seconds(event), kept = kept?.call?.thread)
        } else {
            calls[refused] = calls[refused].to(item)
            untold.remove(refused)
        }
        open = null
    }

    /** The same call, up to this row. */
    private fun CallLog.Entry.to(item: Item) = copy(rows = rows.first..item.seq)

    /** The question about this ring that the story has come to. Null when it asks him nothing. */
    private fun question(ring: SysEvent): Int? =
        asks(at(ring).inc()).firstOrNull {
            it in view.raw.pending.attempts && !view.pack?.callRoles(it).isNullOrEmpty()
        }

    /** Null when it ran out before he had decided, or when his answer has nothing to do with the phone. */
    private fun role(question: Int): CallRole? =
        view.raw.pending
            .attempt(question)
            .settled
            ?.let { view.pack?.callRoles(question)?.getOrNull(it) }

    /** The questions that can come first from here, whatever the flags say. A road only ever leads forward. */
    private fun asks(pc: Int): List<Int> =
        when (val op = ops.getOrNull(pc)) {
            is Op.Ask -> listOf(op.interaction)
            is Op.Enter -> asks(pc.inc())
            is Op.Jump -> forward(pc, op.to)
            is Op.JumpUnless -> asks(pc.inc()) + forward(pc, op.to)
            else -> emptyList()
        }

    private fun forward(
        from: Int,
        to: Int,
    ): List<Int> = if (to > from) asks(to) else emptyList()

    /** The event of a row is the very one of its instruction, so two equal calls are never taken for one. */
    private fun at(event: SysEvent): Int = ops.indexOfFirst { it.holds(event) }

    /** An end may stand inside an answer: say this, and they hang up. */
    private fun Op.holds(event: SysEvent): Boolean =
        when (this) {
            is Op.Sys -> {
                this.event === event
            }

            is Op.Ask -> {
                view.pack
                    ?.interactions
                    ?.getOrNull(interaction)
                    ?.options
                    .orEmpty()
                    .any { option -> option.outcome.any { it.holds(event) } }
            }

            else -> {
                false
            }
        }

    private companion object {
        const val ONCE = 1
        val untaken = setOf(CallLog.Way.Missed, CallLog.Way.Declined)
    }
}
