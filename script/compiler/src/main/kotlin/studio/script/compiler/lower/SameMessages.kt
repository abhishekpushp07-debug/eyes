package studio.script.compiler.lower

import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Overrides
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.StoryNote
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.ir.withParts

/**
 * Messages that lie on more than one phone, by their `# SAME` mark. It is one message, so whoever points at it on any
 * of these phones has pointed at it: an answer that asks for one of the copies takes each of them.
 */
internal class SameMessages(
    episode: SeasonEpisode,
    contexts: Map<SourceRef, Context>,
) {
    class Copy(
        val id: String,
        val message: Item.Message,
        val thread: ThreadId,
        val words: String,
    )

    val copies: List<Copy> =
        episode.story.notes<StoryNote.Same>().mapNotNull { mark ->
            val message = episode.ast?.items?.find { it.ref == mark.item } as? Item.Message
            val place = message?.let { contexts[it.ref] } as? Context.InThread
            place?.let { Copy(mark.note.id, message, it.id, episode.words(message)) }
        }

    fun widen(overrides: Overrides): Overrides {
        if (copies.isEmpty()) return overrides
        return overrides.copy(targets = overrides.targets.mapValues { it.value.flatMap(::forms).distinct() })
    }

    /** How many messages with copies an answer may name at most, where [target] has more of them than can be mixed. */
    fun most(target: Target): Int? {
        val ways = target.parts().map { forms(it).size }.sortedDescending()
        val mixed = ways.runningFold(ONE) { all, part -> minOf(all * part, MANY) }
        return if (mixed.last() == MANY) mixed.indexOf(MANY).dec() else target.parts().firstNotNullOfOrNull(::most)
    }

    private fun forms(target: Target): List<Target> {
        if (target is Target.Message) return listOf(target) + others(target).map { Target.Message(it, target.fragment) }
        val parts = target.parts().map(::forms)
        if (parts.isEmpty()) return listOf(target)
        if (parts.fold(ONE) { all, part -> minOf(all * part.size, MANY) } == MANY) return onEachPhone(target)
        val none = listOf(emptyList<Target>())
        return parts
            .fold(none) { rows, part ->
                rows.flatMap { row ->
                    part.map { row + it }
                }
            }.mapNotNull(target::holding)
    }

    /** Every copied part doubles the forms. Where there are too many, he points at all of it on one phone or as it is asked. */
    private fun onEachPhone(target: Target): List<Target> =
        (listOf(target) + copies.map { it.thread.phone }.distinct().mapNotNull { on(it, target) }).distinct()

    private fun on(
        phone: String,
        target: Target,
    ): Target? {
        if (target is Target.Message) {
            val there = (listOf(target.thread) + others(target)).find { it.phone == phone } ?: return target
            return Target.Message(there, target.fragment)
        }
        val parts = target.parts().ifEmpty { return target }.map { on(phone, it) ?: return null }
        return target.holding(parts)
    }

    /** The id of a conversation begins with the phone it lies on. */
    private val ThreadId.phone get() = value.substringBefore('-')

    /** A target carries every word of its message. One that merely contains them is another message. */
    private fun others(target: Target.Message): List<ThreadId> {
        val here = copies.filter { it.thread == target.thread && it.words == target.fragment }.map { it.id }
        return copies.filter { it.id in here && it.thread != target.thread }.map { it.thread }.distinct()
    }

    private companion object {
        const val ONE = 1
        const val MANY = 65
    }
}

/** The same form around [parts]. An open end stays open, and three of five are three of five. */
private fun Target.holding(parts: List<Target>): Target? {
    val next = parts.iterator()
    return when (this) {
        is Target.Sequence -> Target.Sequence(parts, openTail)
        is SetOf -> parts.toSet().let { SetOf(it, minOf(enough, it.size)) }
        else -> withParts { next.next() }
    }
}
