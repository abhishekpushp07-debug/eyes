package studio.engine.phone

import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable

private const val SEEDED = 0

/** No name of anybody who writes here has been on his screen. A chat of the past waits for its file. */
internal val NAMELESS: Set<ThreadKind> = setOf(ThreadKind.UNKNOWN_NUMBER, ThreadKind.ARCHIVE)

/**
 * The name of [who] has stood before the player: over a line or at the head of a conversation, on a phone he has held.
 * What he wrote as that person himself shows no name. [until] is the first row he has not seen.
 */
internal fun RevealedWorld.names(
    who: ContactId,
    phones: PhonesTable,
    until: Int,
): Boolean {
    val first = pack?.let(PhoneTurns.TABLE::of)?.phone
    val held = raw.hands.filter { it.since < until }.map { it.phone } + first
    return raw.cast.threads.any { thread ->
        val lies = phones.deviceOf(thread.id)?.takeIf { it.id in held }
        val head = thread.kind != ThreadKind.GROUP && who in thread.members
        lies != null && thread.kind !in NAMELESS &&
            items(OpContext.InThread(thread.id)).any { row ->
                row.seq < until && reader(row, lies) != who && (head || (row as? Item.Bubble)?.from == who)
            }
    }
}

/** Who the player was when he had this row before him. What was there from the start was the owner's to read. */
private fun RevealedWorld.reader(
    row: Item,
    lies: Device,
): ContactId? = if (row.seq > SEEDED) Phones.handAt(this, row.seq)?.holder else lies.owner
