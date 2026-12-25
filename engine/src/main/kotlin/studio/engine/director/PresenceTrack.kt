package studio.engine.director

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.query.PresenceLabel
import studio.engine.query.ThreadPresence
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext

/** Keep only deadlines for incoming messages. The shared actor advances them with the receipt clock. */
internal class PresenceTrack(
    private val cast: Cast,
    private val pacing: PacingMath,
    private val lingerMs: Long,
) {
    private val peers = cast.directPeers()
    private val cursors = mutableMapOf<ThreadId, ThreadPresence>()
    private val deadlines = mutableMapOf<ThreadId, Long>()
    private var now = ZERO_MS

    var states: PersistentMap<ThreadId, DirectorState.PeerStatus> = persistentMapOf()
        private set

    val nextDelayMs: Long get() = deadlines.values.minOrNull()?.minus(now) ?: Long.MAX_VALUE

    fun reveal(
        context: Ctx,
        item: Item,
        pace: Pace,
    ) {
        if (item is Item.Pill && (item.event.kind == "contact.gone" || item.event.kind == "presence.gone")) {
            val contact = cast.eventContact(item.event) ?: return
            for ((id, peer) in peers) if (peer == contact) update(id, item, pace)
        } else if (context is OpContext.InThread) {
            update(context.id, item, pace)
        }
    }

    private fun update(
        id: ThreadId,
        item: Item,
        pace: Pace,
    ) {
        val contact = peers[id] ?: return
        val cursor = cursors[id] ?: ThreadPresence(id, contact, lingerMs)
        val duration = pacing.scale(lingerMs, pace).coerceAtMost(Long.MAX_VALUE - now)
        val next = cursor.fold(cast, item, now, duration)
        if (next === cursor) return
        cursors[id] = next
        val label = next.at(now)
        if (item is Item.Bubble && duration > ZERO_MS && label != next.at(now + duration)) {
            deadlines[id] = now + duration
        } else {
            deadlines.remove(id)
        }
        publish(id, label)
    }

    fun elapse(duration: Long) {
        if (deadlines.isEmpty()) return
        now += duration
        val pending = deadlines.iterator()
        while (pending.hasNext()) {
            val (id, deadline) = pending.next()
            if (deadline <= now) {
                pending.remove()
                publish(id, cursors.getValue(id).at(now))
            }
        }
    }

    private fun publish(
        id: ThreadId,
        label: PresenceLabel,
    ) {
        states =
            when (label) {
                PresenceLabel.Blank -> states.removing(id)
                PresenceLabel.Online -> states.putting(id, DirectorState.PeerStatus(true, null))
                is PresenceLabel.Seen -> states.putting(id, DirectorState.PeerStatus(false, label.written))
            }
    }
}

private fun Cast.directPeers(): Map<ThreadId, ContactId> {
    val people = contacts.filter { it.kind == ContactKind.PERSON }.mapTo(mutableSetOf()) { it.id }
    return buildMap {
        for (thread in threads) {
            if (thread.kind != ThreadKind.CHAT) continue
            val contact = thread.members.singleOrNull { it in people } ?: continue
            put(thread.id, contact)
        }
    }
}
