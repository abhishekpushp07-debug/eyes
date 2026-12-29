package studio.engine.vm

import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

// What lay on the table of a case is remembered by what it is and never by its words: a message is its conversation
// and its row. A new wording in an update then changes nothing, and a save holds no line of the story.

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
    if (table.items.none { it is Target.Message }) return submitted
    val kept = SetOf(table.items.map(::reference).toSet() + Target.Message(ThreadId("unmatched"), ""))
    return (submitted as? Target.Against)?.copy(target = kept) ?: kept
}

private fun World.reference(paper: Target): Target {
    val seq = (paper as? Target.Message)?.let(::firstMessageSequence) ?: return paper
    return Target.Sequence(listOf(Target.Thread(paper.thread), Target.Pick(seq)))
}

/** The conversation and the row of a message that was kept in this way. */
internal fun Target.messageRow(): Pair<ThreadId, Int>? {
    val parts = (this as? Target.Sequence)?.items.orEmpty()
    val thread = parts.firstOrNull() as? Target.Thread ?: return null
    return (parts.last() as? Target.Pick)?.let { thread.id to it.index }
}

/** The grounds that a kept table stood on. What a player lays has no number in it. */
internal fun InteractionDef.settledBy(table: Target): Target.Pick? {
    val number = table.table()?.items?.firstNotNullOfOrNull { it as? Target.Pick } ?: return null
    return number.takeIf { declared(it)?.isDeclaration() == true }
}

/** The target that a number stands for, counted through the options in the writer's order. */
internal fun InteractionDef.declared(number: Target.Pick): Target? =
    options.flatMap { it.targets }.getOrNull(number.index)
