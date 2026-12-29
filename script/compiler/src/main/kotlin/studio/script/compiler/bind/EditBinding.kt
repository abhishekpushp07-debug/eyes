package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.Body
import studio.script.model.ir.Op

internal val editKeys: Map<String, Set<String>> = mapOf("edit" to setOf("at", "of"))

private val LINE = ProblemCode.BIND_EDIT_LINE
private const val EDITED = "msg.edited"
private const val NEW_WORDS = "text"
private const val WRITER = "who"

/** Stands in for `studio.script.model.story.Edit`: the system line [item] changes the message [of]. */
internal data class EditRow(
    val item: Int,
    val of: Int,
)

/** Which message a line such as "This message was deleted" is about. It may stand in a feed or in any chat. */
internal class EditBinding(
    private val lines: EpisodeLines,
) {
    fun read(blocks: (String) -> List<BindingBlock>): Outcome<List<EditRow>> {
        val problems = mutableListOf<Problem>()
        val taken = mutableMapOf<Int, SourceRef>()
        val rows =
            blocks("edit").mapNotNull { block ->
                val row = row(block)
                problems.addAll(row.problemsOrEmpty())
                val edit = row.getOrNull() ?: return@mapNotNull null
                val other = taken.putIfAbsent(edit.item, block.ref) ?: return@mapNotNull edit
                val line = lines.refs[edit.item].line
                val both = "Line $line already changes a message in the block on line ${other.line} of this file"
                problems.add(invalid(block.ref, "$both. One line changes one message", ProblemCode.BIND_DUPLICATE_KEY))
                null
            }
        return if (problems.isEmpty()) Outcome.Ok(rows) else Outcome.Err(problems)
    }

    private fun row(block: BindingBlock): Outcome<EditRow> =
        change(block).flatMap { item ->
            lines.message(block["of"], block.ref, LINE).flatMap { of ->
                val at = lines.refs[item]
                val message = lines.refs[of]
                val both = "Line ${at.line} cannot change line ${message.line}"
                when {
                    lines.thread(at)?.id != lines.thread(message)?.id -> {
                        refused(block.ref, "$both: they stand under different @ headings", LINE)
                    }

                    of > item -> {
                        refused(block.ref, "$both, which is only written later. Change a message further up", LINE)
                    }

                    else -> {
                        rewording(item, of)?.let { refused(block.ref, it, LINE) } ?: Outcome.Ok(EditRow(item, of))
                    }
                }
            }
        }

    /** Why new words cannot go onto the message [of]. Taking a message down is free: whoever runs a page may do it. */
    private fun rewording(
        item: Int,
        of: Int,
    ): String? {
        val event = (lines.pack.ops[item] as Op.Sys).event
        val message = lines.pack.ops[of] as Op.Say
        val changes = event.fields[WRITER]?.let(lines::person)
        val writer =
            lines.title.cast.contacts
                .find { it.id == message.from }
        val line = lines.refs[of].line
        return when {
            event.kind != EDITED -> null
            changes != null && changes != writer -> "${writer?.name} wrote line $line. ${changes.name} cannot change it"
            message.body !is Body.Text -> "Line $line is not plain text, so no words can change. Delete it instead"
            else -> null
        }
    }

    private fun change(block: BindingBlock): Outcome<Int> =
        lines.find(block["at"], block.ref).flatMap { line ->
            val pc = lines.operations(line.ref).singleOrNull()
            val event = (pc?.let(lines.pack.ops::get) as? Op.Sys)?.event
            when {
                pc == null || line !is Item.Event || event?.kind !in setOf(EDITED, EventKinds.MSG_DELETED) -> {
                    val how = "Point at a line such as event(\"This message was deleted\")"
                    refused(block.ref, "Line ${line.ref.line} does not edit or delete a message. $how", LINE)
                }

                event?.kind == EDITED && event.fields[NEW_WORDS].isNullOrBlank() -> {
                    val how = "The pattern for $EDITED in title.toml must catch them as (?<$NEW_WORDS>…)"
                    refused(block.ref, "Line ${line.ref.line} brings no new words. $how", LINE)
                }

                else -> {
                    Outcome.Ok(pc)
                }
            }
        }
}
