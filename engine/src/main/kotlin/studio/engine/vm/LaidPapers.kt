package studio.engine.vm

import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Details
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

// What lay on the table of a case is remembered by what it is and never by its words: a message is its conversation
// and its row. A new wording in an update then changes nothing, and a save holds no line of the story.

/** It fits no message, so what holds it is refused, whatever the script says now. */
internal val UNMATCHED: Target = Target.Message(ThreadId("unmatched"), "")

/** The papers of a submission, when it is a table at all. */
internal fun Target.table(): SetOf? = ((this as? Target.Against)?.target ?: this) as? SetOf

/** An accepted table, together with the number of the grounds that took it. */
internal fun World.laid(
    grounds: Target.Pick,
    table: SetOf,
): SetOf = SetOf(setOf(grounds) + table.items.map(::reference))

/** A refused table, so that he finds it again. The empty message keeps it refused, whatever its papers would do now. */
internal fun World.refused(submitted: Target): Target {
    val table = submitted.table() ?: return submitted
    val papers = table.items.mapTo(linkedSetOf(), ::reference)
    if (papers == table.items) return submitted
    val kept = SetOf(papers + UNMATCHED)
    return (submitted as? Target.Against)?.copy(target = kept) ?: kept
}

/** Of a mark in a message only the message is kept. */
internal fun World.reference(paper: Target): Target =
    when (paper) {
        is Target.Message -> firstMessageSequence(paper)?.let { rowIn(paper.thread, it) } ?: paper
        is Phrase -> reference(paper.of)
        is Details -> reference(paper.of)
        else -> paper
    }

internal fun rowIn(
    thread: ThreadId,
    seq: Int,
): Target = Target.Sequence(listOf(Target.Thread(thread), Target.Pick(seq)))

/** The conversation and the row of a message that was kept in this way. */
internal fun Target.messageRow(): Pair<ThreadId, Int>? {
    val parts = (this as? Target.Sequence)?.items.orEmpty()
    val thread = parts.firstOrNull() as? Target.Thread ?: return null
    return (parts.last() as? Target.Pick)?.let { thread.id to it.index }
}
