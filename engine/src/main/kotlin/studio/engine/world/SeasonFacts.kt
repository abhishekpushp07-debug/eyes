package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.silent
import studio.engine.query.PresenceLabel
import studio.engine.query.ThreadPresence
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

/**
 * What of an evening is still true the next morning: who is in which group, what stood under a name, what a number was
 * called and which conversations there are. It follows from what was revealed to him and from nothing else.
 */
public typealias SeasonFacts = Carry.SeasonFacts

private const val NONE = 0
private const val NOW = 0L
private val farewells = setOf("presence.gone", "contact.gone")

/**
 * What this evening leaves behind, after the [last] one. Its last operation asks, and nothing is saved before the last row
 * has been read. Only what is no longer as the title has it is written, so an evening that changed nothing leaves nothing.
 * No row of a story gives a number a name yet, and none is told apart by its phone: both are passed on as they came.
 */
internal fun World.seasonFacts(last: SeasonFacts?): SeasonFacts? {
    val before = last ?: SeasonFacts()
    val now = before.copy(members = members(before), presence = presence(before), threads = conversations(before))
    return now.takeUnless { it == SeasonFacts() }
}

private fun World.members(before: SeasonFacts): PersistentMap<ThreadId, PersistentList<ContactId>> {
    val start = cast.threads.associate { it.id to it.members.toSet() }
    return threads.entries.fold(before.members) { known, (id, state) ->
        if (state.members == start[id]) known else known.putting(id, state.members.toPersistentList())
    }
}

/**
 * The last line that the head of a chat showed. Whoever wrote after it, or is gone, has none. Somebody who writes to him
 * from two phones has two heads, and as long as nothing fills [SeasonFacts.phones] neither of them is kept.
 */
private fun World.presence(before: SeasonFacts): PersistentMap<ContactId, String> {
    val rows = threads.values.flatMap { it.items } + timelines.values.flatten()
    val gone = rows.filter { it is Item.Pill && it.event.kind in farewells }
    val chats =
        cast.threads.filter { it.kind == ThreadKind.CHAT }.groupBy {
            it.members.singleOrNull { who ->
                who !=
                    player
            }
        }
    return chats.entries.fold(before.presence) { known, (contact, own) ->
        val chat = own.singleOrNull()
        if (contact == null || chat == null) return@fold known
        val unseen = ThreadPresence(chat.id, contact, NOW)
        val tonight = (threads[chat.id]?.items.orEmpty() + gone).sortedBy { it.seq }
        val seen = tonight.fold(unseen) { last, row -> last.fold(cast, row, NOW) }
        val label = seen.at(Long.MAX_VALUE)
        when {
            seen === unseen -> known
            label is PresenceLabel.Seen -> known.putting(contact, label.written)
            else -> known.removing(contact)
        }
    }
}

private fun World.conversations(before: SeasonFacts): PersistentSet<ThreadId> {
    val old = cast.threads.filter { it.preexisting }.map { it.id }
    val begun = threads.filterValues { state -> state.items.any { it.seq > NONE && !it.silent } }.keys
    return before.threads.addingAll(begun - old)
}

/** The cast as this evening finds it. Somebody whom an update of the title took out is in no group any more. */
internal fun Cast.after(facts: SeasonFacts?): Cast {
    if (facts == null) return this
    val people = contacts.mapTo(mutableSetOf()) { it.id }
    return Cast(
        contacts,
        threads.map { thread ->
            val members = facts.members[thread.id]?.filter { it in people } ?: thread.members
            thread.run { ThreadDef(id, written, kind, title, host, members, preexisting || id in facts.threads) }
        },
    )
}
