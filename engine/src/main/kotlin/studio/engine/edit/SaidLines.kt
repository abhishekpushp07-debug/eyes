package studio.engine.edit

import studio.engine.director.RevealedWorld
import studio.engine.query.lasting
import studio.engine.query.visiblePins
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Edit

/** The words that this line says in a chat: those of a message, or those it gave an earlier one. Null for every other line. */
internal fun Item.said(): String? =
    when (this) {
        is Item.Bubble -> searchableText()
        is Item.Pill -> event.fields[Edit.WORDS]?.takeIf { event.kind == Edit.EDITED && it.isNotBlank() }
        else -> null
    }

/** What can be looked up in a thread, in the words of now. A call keeps only the words that somebody kept. */
internal fun RevealedWorld.standing(thread: ThreadId): List<Item> =
    if (raw.cast.threads.any {
            it.id == thread && it.kind == ThreadKind.CALL
        }
    ) {
        lasting(thread)
    } else {
        worded(OpContext.InThread(thread))
    }

/** Message [seq] as it reads now, or the message that line [seq] changed. Null when it was taken down or is not known here. */
internal fun RevealedWorld.readable(
    context: OpContext.InThread,
    seq: Int,
): Item.Bubble? {
    val message = messageBehind(context, seq) ?: return null
    val rows = standing(context.id)
    return rows.getOrNull(rows.binarySearchBy(message) { it.seq }) as? Item.Bubble
}

/** Whether line [seq] gave its message the words that stand on the screen now. */
internal fun RevealedWorld.reads(
    context: OpContext.InThread,
    seq: Int,
): Boolean = readable(context, seq)?.let { sources(context, it.seq).last() } == seq

/** Message [seq] while it stands there with the words that this line gave it: only then can he hand it in. */
internal fun RevealedWorld.onScreen(
    context: OpContext.InThread,
    seq: Int,
): Item.Bubble? = readable(context, seq)?.takeIf { reads(context, seq) }

/**
 * The line that says what message [seq] says now: its own, or the last one that changed it. A piece he hands in names this one,
 * for the row of the message still has its first words.
 */
internal fun RevealedWorld.saying(
    thread: ThreadId,
    seq: Int,
): Int = sources(OpContext.InThread(thread), seq).last()

/** What the player holds of this line, in the words of then. Null for a line that says nothing. */
internal fun SessionState.held(
    thread: ThreadId,
    seq: Int,
): Item.Bubble? = kept(PlayerPin(thread, seq, episode.episode)) as? Item.Bubble

/** What he kept in other words than those that stand there now, by conversation: from before a change, or before it came down. */
internal fun SessionState.heldBefore(): Map<ThreadId, List<Item.Bubble>> =
    visiblePins()
        .saved
        .filterNot { view.reads(OpContext.InThread(it.thread), it.seq) }
        .mapNotNull { pin -> held(pin.thread, pin.seq)?.let { pin.thread to it } }
        .distinct()
        .groupBy({ it.first }, { it.second })

/** Who touches a message means what it says now, so his answer names the line that gave it these words. A kept line names itself. */
internal fun RevealedWorld.asRead(input: Input.Submit): Input.Submit {
    val seq = input.seq.takeUnless { input.saved } ?: return input
    val thread = input.target.thread() ?: return input
    return input.copy(seq = saying(thread, seq))
}

private fun Target.thread(): ThreadId? =
    (this as? Target.Message)?.thread ?: parts().firstNotNullOfOrNull { it.thread() }
