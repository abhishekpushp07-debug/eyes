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

/** A conversation lies on its phone, any other row on the one it came to. The place of a scene is on every phone. */
internal fun RevealedWorld.holds(
    place: Ctx,
    seq: Int = revealed,
): Boolean {
    if (raw.phones.isEmpty()) return true
    val here = Phones.handAt(this, revealed)?.phone ?: return true
    val on = if (place is OpContext.InThread) raw.phones[place.id] ?: here else Phones.handAt(this, seq)?.phone
    return on == here
}

internal val RevealedWorld.conversationsInHand: List<ThreadDef>
    get() {
        val all = raw.cast.threads
        return if (raw.phones.isEmpty()) all else all.filter { holds(OpContext.InThread(it.id)) }
    }

internal fun RevealedWorld.rowsInHand(place: Ctx): List<Item> {
    val all = items(place)
    return if (raw.phones.isEmpty() || place == OpContext.InScene) all else all.filter { holds(place, it.seq) }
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
        screen.copy(notices = inHand(screen.notices), recap = screen.recap?.let { Recap(inHand(it.lastNotices)) })
    }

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
