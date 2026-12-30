package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext

/** Every call of the phone in the hand, in story order. [unseen] counts the missed ones that he has not looked at yet. */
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
        /** The phone it stands on. Null for a title that is one phone. The same call may stand on two. */
        val phone: PhoneId? = null,
    )

    public enum class Way { Missed, Declined, Answered, Placed, NoAnswer }
}

/** [seen] is how many missed calls of the phone in the hand the player has looked at. */
public fun SessionState.callLog(
    earlier: List<CallLog.Entry> = emptyList(),
    seen: Int? = null,
): CallLog {
    val phone = Phones.inHand(this)?.phone
    val calls = (earlier + view.calls(live = call != CallState.Idle)).filter { it.phone == phone }
    val missed = calls.count { it.way == CallLog.Way.Missed }
    return CallLog(calls.toPersistentList(), (missed - (seen ?: NONE)).coerceAtLeast(NONE))
}

/** What has been said in the call on the screen, in its order. When the call goes, its words go with it. */
public fun SessionState.callWords(): PersistentList<Item> {
    val now = call
    val with =
        when (now) {
            is CallState.Connected -> now.with
            is CallState.Ended -> now.with
            is CallState.Dialing, is CallState.Ringing, CallState.Idle -> return persistentListOf()
        }
    // What has its length already is the call before this one: he is on the line, and nobody has said a word yet.
    val from =
        view
            .calls()
            .lastOrNull { it.contact == with }
            ?.takeUnless { now is CallState.Connected && it.seconds != null }
            ?.rows
            ?.first ?: return persistentListOf()
    val lines =
        view.raw.cast.threads
            .filter { it.kind == ThreadKind.CALL && it.members.singleOrNull() == with }
    return lines
        .flatMap { view.items(OpContext.InThread(it.id)) }
        .filter { it.seq >= from && it !is Item.Pill }
        .toPersistentList()
}

/** A call that is [live] stands on the screen and not yet in the log. */
internal fun RevealedWorld.calls(live: Boolean = false): List<CallLog.Entry> {
    val lines =
        raw.cast.threads
            .filter { it.kind == ThreadKind.CALL }
            .associateBy { OpContext.InThread(it.id) }
    val oldChats =
        raw.cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf()) { it.id }
    val hand = Phones.handAt(this, revealed)?.phone
    val rows =
        ((raw.threads.keys - oldChats).map(OpContext::InThread) + raw.timelines.keys).flatMap { context ->
            val line = lines[context]
            items(context)
                .filter { it.seq >= NONE && (line != null || it is Item.Pill) }
                .map { Triple(it, line, if (hand == null) null else phoneOf(context, it)) }
        }
    val phones =
        rows.sortedBy { (item) -> item.seq }.groupBy { (_, _, phone) -> phone }.map { (phone, own) ->
            val fold = CallFold(this, phone)
            for ((item, line) in own) fold.read(item, line)
            fold.calls.filterIndexed { index, _ -> !live || phone != hand || index != fold.open }
        }
    return phones.flatten().sortedBy { it.rows.first }
}

/** A conversation names its phone. What lies in no conversation came to the one in the hand. */
private fun RevealedWorld.phoneOf(
    context: Ctx,
    item: Item,
): PhoneId? {
    val thread = (context as? OpContext.InThread)?.id ?: return Phones.handAt(this, item.seq)?.phone
    return PhoneId(thread.value.substringBefore('-'))
}

/** What can be looked up in a thread. A call leaves its ring and its length, and its words only when it was kept. */
internal fun RevealedWorld.lasting(thread: ThreadId): List<Item> {
    val rows = items(OpContext.InThread(thread))
    if (raw.cast.threads.none { it.id == thread && it.kind == ThreadKind.CALL }) return rows
    val kept = calls().filter { it.kept == thread }
    return rows.filter { row -> row is Item.Pill || kept.any { row.seq in it.rows } }
}

private const val NONE = 0
