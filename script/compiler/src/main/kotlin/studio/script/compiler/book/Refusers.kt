package studio.script.compiler.book

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.compiler.check.openUntil
import studio.script.compiler.lower.blocks
import studio.script.model.ThreadDef
import studio.script.model.ir.Anchor
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.words

/** Stands for the words of an answer to a paper that proves nothing. They are in no script, and no line of one has a break. */
internal const val REFUSAL = "\n"

/**
 * Who gives that answer to the question at [pc]: the other one in a chat of two, and in a group whoever spoke last or said
 * the words that the question quotes. Where a branch or an answer decides who that was, each of them may.
 */
internal fun EpisodePack.refusers(
    pc: Int,
    chat: ThreadDef,
    player: ContactId,
    history: List<SeedEntry>,
): Set<ContactId> {
    (chat.members - player).singleOrNull()?.let { return setOf(it) }
    val quoted = (interactions[(ops[pc] as Op.Ask).interaction].anchor as? Anchor.ByText)?.fragment.orEmpty()
    val means = { from: ContactId, words: String -> from != player && quoted in Fold.normalize(words) }
    val old = setOfNotNull(history.lastOrNull { it.thread == chat.id && means(it.sender, it.text) }?.sender)
    val blocks = ops.blocks()
    return heard(chat.id, pc).fold(old) { last, at ->
        val ways = said(ops[at]).map { way -> way.lastOrNull { means(it.from, it.body.words()) }?.from }
        val certain = null !in ways && openUntil(at) == null && (blocks[at] == null || blocks[at] == blocks[pc])
        ways.filterNotNullTo(if (certain) mutableSetOf() else last.toMutableSet())
    }
}

/** The operations before [pc] at which somebody says something in this chat. */
private fun EpisodePack.heard(
    chat: ThreadId,
    pc: Int,
): List<Int> {
    var here = false
    return ops.indices.take(pc).filter { at ->
        (ops[at] as? Op.Enter)?.let { here = it.context == OpContext.InThread(chat) }
        here && said(ops[at]).isNotEmpty()
    }
}

/** One way to hear a line, and one for each answer of a question. */
private fun EpisodePack.said(op: Op): List<List<Op.Say>> =
    when (op) {
        is Op.Say -> listOf(listOf(op))
        is Op.Ask -> interactions[op.interaction].options.map { it.outcome.filterIsInstance<Op.Say>() }
        else -> emptyList()
    }
