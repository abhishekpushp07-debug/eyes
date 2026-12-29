package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.CALL_DIALING
import studio.engine.director.CALL_INCOMING
import studio.engine.director.CALL_MISSED
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.phone.conversationsInHand
import studio.engine.phone.phoneOf
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.CallRole
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript

/** Every call of the season on the phone in hand, in story order. [unseen] counts the missed ones that the player has not looked at yet. */
public data class CallLog(
    val calls: PersistentList<Entry>,
    val unseen: Int,
) {
    /** Read from what the player saw alone. It never says what another answer would have brought. */
    @Suppress("LongParameterList")
    public data class Entry(
        val episode: Int,
        /** The rows of its episode from the ring to the end. */
        val rows: IntRange,
        val who: String,
        val contact: ContactId?,
        val at: StoryInstant?,
        val way: Way,
        val times: Int = 1,
        val seconds: Int? = null,
        val video: Boolean = false,
        /** Where its words are, when somebody kept them. Of every other call they are gone. */
        val kept: ThreadId? = null,
    )

    public enum class Way { Missed, Declined, Answered, Placed, NoAnswer }
}

/** [seen] is how many missed calls of the season the player has looked at. */
public fun SessionState.callLog(
    earlier: List<CallLog.Entry> = emptyList(),
    seen: Int? = null,
): CallLog {
    val calls = earlier + view.calls(live = call != CallState.Idle, on = Phones.inHand(this)?.phone)
    val missed = calls.count { it.way == CallLog.Way.Missed }
    return CallLog(calls.toPersistentList(), (missed - (seen ?: NONE)).coerceAtLeast(NONE))
}

/** What has been said in the call on the screen, in its order. When the call goes, its words go with it. */
public fun SessionState.callWords(): PersistentList<Item> {
    val with =
        when (val now = call) {
            is CallState.Connected -> now.with
            is CallState.Ended -> now.with
            is CallState.Dialing, is CallState.Ringing, CallState.Idle -> return persistentListOf()
        }
    val spoken = setOf(CallLog.Way.Answered, CallLog.Way.Placed)
    val from =
        view
            .calls(on = Phones.inHand(this)?.phone)
            .lastOrNull { it.contact == with && it.way in spoken }
            ?.rows
            ?.first ?: return persistentListOf()
    val lines =
        view.conversationsInHand
            .filter { it.kind == ThreadKind.CALL && it.members.singleOrNull() == with }
    return lines
        .flatMap { view.items(OpContext.InThread(it.id)) }
        .filter { it.seq >= from && it !is Item.Pill }
        .toPersistentList()
}

/** A call that is [live] stands on the screen and not yet in the log. The calls of every phone, or those [on] one. */
internal fun RevealedWorld.calls(
    live: Boolean = false,
    on: PhoneId? = null,
): List<CallLog.Entry> {
    val lines =
        raw.cast.threads
            .filter { it.kind == ThreadKind.CALL }
            .associateBy { OpContext.InThread(it.id) }
    val oldChats =
        raw.cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf()) { it.id }
    val rows =
        ((raw.threads.keys - oldChats).map(OpContext::InThread) + raw.timelines.keys).flatMap { context ->
            val line = lines[context]
            items(context)
                .filter { it.seq >= NONE && (line != null || it is Item.Pill) }
                .map { CallRow(phoneOf(context, it.seq), it, line) }
        }
    // Who rings on one phone is not on the line on another.
    return rows
        .groupBy { it.phone }
        .filterKeys { on == null || it == on }
        .values
        .flatMap { own ->
            val fold = CallFold(this)
            for (row in own.sortedBy { it.item.seq }) fold.read(row.item, row.line)
            fold.calls.filterIndexed { index, _ -> !live || index != fold.open }
        }.sortedBy { it.rows.first }
}

private class CallRow(
    val phone: PhoneId?,
    val item: Item,
    val line: ThreadDef?,
)

/** What can be looked up in a thread. A call leaves its ring and its length, and its words only when it was kept. */
internal fun RevealedWorld.lasting(thread: ThreadId): List<Item> {
    val rows = items(OpContext.InThread(thread))
    if (raw.cast.threads.none { it.id == thread && it.kind == ThreadKind.CALL }) return rows
    val kept = calls().filter { it.kept == thread }
    return rows.filter { row -> row is Item.Pill || kept.any { row.seq in it.rows } }
}

/** One pass over the rows as they came, whatever was on the screen. */
private class CallFold(
    private val view: RevealedWorld,
) {
    val calls = mutableListOf<CallLog.Entry>()
    var open: Int? = null
        private set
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
                open = add(item, event, unanswered(event))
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

    private fun contact(event: SysEvent): ContactId? =
        view.raw.cast
            .resolve(who(event))
            ?.id

    /** The call that this row goes on with. Whoever else was on the phone before is gone: his call is over as it stands. */
    private fun openWith(
        contact: ContactId?,
        event: SysEvent,
    ): Int? {
        val index = open ?: return null
        val call = calls[index]
        return index.takeIf {
            if (contact ==
                null
            ) {
                call.contact == null && call.who == who(event)
            } else {
                call.contact == contact
            }
        }
    }

    private fun who(event: SysEvent): String = event.fields["who"] ?: event.fields["who2"].orEmpty()

    private fun add(
        item: Item,
        event: SysEvent,
        way: CallLog.Way,
        contact: ContactId? = contact(event),
    ): Int {
        val rows = item.seq..item.seq
        val video = event.fields["kind"] == "video"
        val (episode, who, times) = Triple(view.raw.episode.episode, who(event), times(event))
        calls.add(CallLog.Entry(episode, rows, who, contact, item.at, way, times, video = video))
        return calls.lastIndex
    }

    private fun times(event: SysEvent): Int = event.fields["n"]?.toIntOrNull()?.coerceAtLeast(ONCE) ?: ONCE

    /** The ring that he has just heard and the line which says that he missed it are one call. */
    private fun miss(
        item: Item,
        event: SysEvent,
    ) {
        val rang = openWith(contact(event), event)?.takeIf { calls[it].way == CallLog.Way.Missed }
        if (rang == null) {
            add(item, event, CallLog.Way.Missed)
        } else {
            calls[rang] = calls[rang].let { it.copy(rows = it.rows.first..item.seq, times = times(event)) }
        }
        open = null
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
        calls[index] = call.copy(way = way, rows = call.rows.first..item.seq)
        return index
    }

    private fun end(
        item: Item,
        event: SysEvent,
    ) {
        val index = connect(item, event)
        val at = at(event)
        val kept = scripts.firstOrNull { it.kept && at in it.opensAt..it.endsAt }
        calls[index] = calls[index].copy(seconds = CallScript.seconds(event), kept = kept?.call?.thread)
        open = null
    }

    /** Without a role the ring ran out, or nobody was asked. */
    private fun unanswered(ring: SysEvent): CallLog.Way {
        val asked = ops.drop(at(ring).inc()).firstOrNull { it !is Op.Enter } as? Op.Ask
        val answer =
            asked?.let {
                view.raw.pending
                    .attempt(it.interaction)
                    .settled
            }
        val role = answer?.let { view.pack?.callRoles(asked.interaction)?.getOrNull(it) }
        return if (role == CallRole.Decline || role == CallRole.Message) CallLog.Way.Declined else CallLog.Way.Missed
    }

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
}

private const val NONE = 0
private const val ONCE = 1
