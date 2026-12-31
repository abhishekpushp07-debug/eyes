package studio.engine.phone

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.Recap
import studio.engine.director.RevealedWorld
import studio.engine.query.IncomingIds
import studio.engine.query.unreadCount
import studio.engine.session.SessionState
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable

/** On which phone each conversation lies. Empty for a title that is one phone, and then nobody asks any further. */
internal fun TitlePack.conversations(): PersistentMap<ThreadId, PhoneId> =
    PhonesTable.TABLE
        .of(this)
        ?.devices
        .orEmpty()
        .flatMap { phone -> phone.threads.map { it to phone.id } }
        .toMap()
        .toPersistentMap()

/** A conversation lies on its phone, any other row on the one it came to. Null for a title that is one phone. */
internal fun RevealedWorld.phoneOf(
    place: Ctx,
    seq: Int,
): PhoneId? {
    if (raw.phones.isEmpty()) return null
    return (place as? OpContext.InThread)?.let { raw.phones[it.id] ?: named(it.id) } ?: Phones.handAt(this, seq)?.phone
}

/** Who was never spoken to has a line that no table lists. Its id begins with the phone it rings on. */
private fun RevealedWorld.named(line: ThreadId): PhoneId? =
    raw.phones.values.firstOrNull { line.value.startsWith("${it.value}-") }

/** Without a row it is asked of the place alone, and the place of a scene is on every phone. */
internal fun RevealedWorld.holds(
    place: Ctx,
    seq: Int = revealed,
): Boolean {
    if (raw.phones.isEmpty()) return true
    val here = Phones.handAt(this, revealed)?.phone ?: return true
    return phoneOf(place, seq) == here
}

/** Which conversations lay on the phone that was in hand when this row came. */
internal fun RevealedWorld.onPhoneAt(seq: Int): (ThreadId) -> Boolean {
    val phone = if (raw.phones.isEmpty()) null else Phones.handAt(this, seq)?.phone
    return { phone == null || (raw.phones[it] ?: phone) == phone }
}

/** The two phones of a change, the one that was laid down first. Null for any other row, and when only the holder is new. */
internal fun RevealedWorld.changeAt(seq: Int): Pair<PhoneId, PhoneId>? {
    if (raw.hands.none { it.since == seq }) return null
    val old = Phones.handAt(this, seq.dec())?.phone ?: return null
    val new = Phones.handAt(this, seq)?.phone ?: return null
    return (old to new).takeIf { old != new }
}

/** Every phone that he has had in his hand by now. Empty for a title that is one phone. */
internal val RevealedWorld.phonesHeld: Set<PhoneId>
    get() {
        val first = Phones.handAt(this, FIRST_ROW)?.phone ?: return emptySet()
        return raw.hands.filter { it.since <= revealed }.mapTo(mutableSetOf(first)) { it.phone }
    }

/** What he may know of: a conversation on a phone that he has held. One that he never held gives nothing away. */
internal fun RevealedWorld.hasHeld(chat: ThreadId): Boolean = raw.phones[chat]?.let { it in phonesHeld } != false

internal val RevealedWorld.conversationsInHand: List<ThreadDef>
    get() {
        val all = raw.cast.threads
        return if (raw.phones.isEmpty()) all else all.filter { holds(OpContext.InThread(it.id)) }
    }

internal fun RevealedWorld.rowsInHand(place: Ctx): List<Item> {
    val all = items(place)
    return when {
        raw.phones.isEmpty() || place == OpContext.InScene -> all
        place is OpContext.InThread && place.id in raw.phones -> if (holds(place)) all else emptyList()
        else -> all.filter { holds(place, it.seq) }
    }
}

internal fun RevealedWorld.inHand(messages: IncomingIds): IncomingIds =
    if (raw.phones.isEmpty()) {
        messages
    } else {
        messages.mutate { all -> all.keys.retainAll { holds(OpContext.InThread(it)) } }
    }

/** The director keeps every notice. What belongs to another phone is left out until that one is taken up again. */
internal fun RevealedWorld.inHand(screen: DirectorState): DirectorState =
    if (raw.phones.isEmpty()) {
        screen
    } else {
        screen.copy(
            notices = inHand(screen.notices),
            recap = screen.recap?.let { it.copy(lastNotices = inHand(it.lastNotices)) },
            deadline = screen.deadline?.takeIf { asksHere(it.interaction) },
        )
    }

/** No script asks on a phone that lies elsewhere. If a pack does, its time runs out in silence and the story goes on. */
private fun RevealedWorld.asksHere(interaction: Int): Boolean = holds(raw.pending.attempt(interaction).context)

private fun RevealedWorld.inHand(notices: PersistentList<Notice>): PersistentList<Notice> =
    notices.removingAll { !holds(it.context, it.seq ?: revealed) }

internal fun SessionState.unreadOn(phone: PhoneId): Int {
    val chats =
        view.raw.phones
            .filterValues { it == phone }
            .keys
    if (view.raw.phones.isEmpty() || phone == Phones.inHand(this)?.phone) return chats.sumOf { unreadCount(it) }
    val through = view.laidDownAt(phone) ?: return NOTHING
    return chats.sumOf { chat ->
        view.incoming[chat].orEmpty().count { it <= through && it > (readThrough[chat] ?: Int.MIN_VALUE) }
    }
}

/** The last row that the player saw with this phone in his hand. Null for one that he never held. */
private fun RevealedWorld.laidDownAt(phone: PhoneId): Int? =
    raw.hands
        .filter { it.since <= revealed }
        .map { it.since.dec() }
        .lastOrNull { Phones.handAt(this, it)?.phone == phone }

private const val NOTHING = 0
private const val FIRST_ROW = 0
