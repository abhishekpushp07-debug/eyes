package studio.engine.query

import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent

private const val START_SEQ = 0

/**
 * One immutable projection per visit and contact. The VM clock is story time, while message linger
 * starts when the director reveals the item. Retain only the last relevant fact, never a message body.
 */
internal class ThreadPresence private constructor(
    private val thread: ThreadId,
    private val contact: ContactId,
    private val lingerMs: Long,
    private val sequence: Int,
    private val presence: Presence,
) {
    constructor(thread: ThreadId, contact: ContactId, lingerMs: Long) :
        this(thread, contact, lingerMs, START_SEQ, Presence())

    fun at(directorMs: Long): PresenceLabel = presence.at(directorMs)

    /** Call when the item becomes visible, not when an entire step is emitted. */
    fun reveal(
        world: World,
        added: Emit.ItemAdded,
        directorMs: Long,
    ): ThreadPresence {
        if ((added.context as? OpContext.InThread)?.id != thread) return this
        if (added.item.seq <= sequence || contact == world.player) return this
        return fold(world.cast, added.item, directorMs)
    }

    /** Rebuild after a seek. Hidden rows have no reveal time, even inside the requested prefix. */
    fun restore(
        world: World,
        throughSeq: Int,
        revealedAtMs: (Int) -> Long?,
    ): ThreadPresence {
        var cursor = ThreadPresence(thread, contact, lingerMs)
        if (contact == world.player) return cursor
        val items = world.threads[thread]?.items ?: return cursor
        for (item in items) {
            if (item.seq > throughSeq) break
            if (item.seq <= START_SEQ) continue
            val at = revealedAtMs(item.seq) ?: continue
            cursor = cursor.fold(world.cast, item, at)
        }
        return cursor
    }

    fun fold(
        cast: Cast,
        item: Item,
        directorMs: Long,
        durationMs: Long = lingerMs,
    ): ThreadPresence {
        if (item.seq <= sequence) return this
        val event =
            when (item) {
                is Item.Bubble -> if (item.from == contact) PresenceEvent.Sent else null
                is Item.Pill -> item.event.presenceFor(cast, contact)
                else -> null
            } ?: return this
        val next = presence.apply(event, directorMs, durationMs)
        return ThreadPresence(thread, contact, lingerMs, item.seq, next)
    }
}

private fun SysEvent.presenceFor(
    cast: Cast,
    contact: ContactId,
): PresenceEvent? {
    val event =
        when (kind) {
            "presence.online" -> PresenceEvent.Online
            "presence.seen" -> PresenceEvent.Seen(fields["when"].orEmpty())
            "group.removed", "group.left", "presence.gone", "contact.gone" -> PresenceEvent.Removed
            else -> return null
        }
    val label = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"] ?: return null
    val written = label.trim()
    val resolved = cast.resolve(written)?.id ?: cast.contacts.firstOrNull { it.id.value == written }?.id
    return event.takeIf { resolved == contact }
}

internal fun PresenceLabel.subtitle(words: Lexicon): String =
    when (this) {
        PresenceLabel.Blank -> ""
        PresenceLabel.Online -> words.text(LexKeys.CHAT_ONLINE)
        is PresenceLabel.Seen -> words.text(LexKeys.CHAT_LAST_SEEN, "when" to written)
    }
