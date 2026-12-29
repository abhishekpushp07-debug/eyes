package studio.script.compiler.lower

import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.StoryNote
import studio.script.model.Fold
import studio.script.model.ir.InteractionDef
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
    )

    val copies: List<Copy> =
        episode.story.notes<StoryNote.Same>().mapNotNull { mark ->
            val message = episode.ast?.items?.find { it.ref == mark.item } as? Item.Message
            val place = message?.let { contexts[it.ref] } as? Context.InThread
            place?.let { Copy(mark.note.id, message, it.id) }
        }

    fun widen(question: InteractionDef): InteractionDef {
        if (copies.isEmpty()) return question
        return question.copy(
            options =
                question.options.map { option ->
                    option.copy(targets = option.targets.flatMap(::forms).distinct())
                },
        )
    }

    private fun forms(target: Target): List<Target> {
        if (target is Target.Message) return listOf(target) + others(target).map { Target.Message(it, target.fragment) }
        val none = listOf(emptyList<Target>())
        val rows = target.parts().fold(none) { rows, part -> rows.flatMap { row -> forms(part).map { row + it } } }
        return if (rows == none) listOf(target) else rows.mapNotNull(target::holding)
    }

    private fun others(target: Target.Message): List<ThreadId> {
        val words = Fold.normalize(target.fragment)
        val here =
            copies
                .filter {
                    it.thread == target.thread && words in
                        Fold.normalize(
                            it.message.text,
                        )
                }.map { it.id }
        return copies.filter { it.id in here && it.thread != target.thread }.map { it.thread }.distinct()
    }
}

/** The same form around [parts]. A declaration with an open end keeps it. */
private fun Target.holding(parts: List<Target>): Target? {
    val next = parts.iterator()
    val changed = withParts { next.next() }
    return if (this is Target.Sequence && openTail) Target.Sequence(parts, openTail = true) else changed
}
