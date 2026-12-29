package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.Edit
import studio.script.model.story.EditTable

/** A line that edits or deletes, and an earlier message under the same heading. */
internal object EditRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val lines = SeasonLines(input)
        return input.episodes.mapNotNull { it.tables.of(EditTable.TABLE) }.flatMap { table ->
            val edits = table.value.edit
            table.faults("edit", edits, ProblemCode.BIND_EDIT_LINE) { edit ->
                val twice = edits.first { it.at == edit.at } !== edit
                val change = if (twice) "changes a message already" else lines.change(edit)
                val message = if (change == null) lines.message(edit) ?: lines.words(edit, input) else null
                change?.let { Fault("at", "${lines.number(edit.at)} $it") }
                    ?: message?.let { Fault("of", "${lines.number(edit.of)} $it") }
            }
        }
    }

    private fun SeasonLines.change(edit: Edit): String? {
        val event = (op(edit.at) as? Op.Sys)?.event
        return when {
            event?.kind == Edit.DELETED -> {
                null
            }

            event?.kind != Edit.EDITED -> {
                "does not change a message, as event(\"This message was deleted\") does"
            }

            event.fields[Edit.WORDS].isNullOrBlank() -> {
                "brings no new words. The pattern for ${Edit.EDITED} in title.toml must catch them as (?<${Edit.WORDS}>…)"
            }

            else -> {
                null
            }
        }
    }

    private fun SeasonLines.message(edit: Edit): String? =
        when {
            op(edit.of) !is Op.Say -> "is not a message, so nothing in it can change"
            thread(edit.of) != thread(edit.at) -> "stands under another @ heading than ${number(edit.at)}"
            edit.at isBefore edit.of -> "is only written after ${number(edit.at)}"
            else -> null
        }

    /** Taking a message down is free: whoever runs a page may do it. New words come from the writer of the old ones. */
    private fun SeasonLines.words(
        edit: Edit,
        input: SeasonInput,
    ): String? {
        val event = (op(edit.at) as Op.Sys).event
        val message = op(edit.of) as Op.Say
        val who = event.fields["who"]?.let { input.source.cast.resolve(it.trim()) }
        return when {
            event.kind == Edit.DELETED -> null
            who != null && who.id != message.from -> "is not from ${who.name}, so ${who.name} cannot change its words"
            message.body !is Body.Text -> "is not plain text, so no words can change. Delete it instead"
            else -> null
        }
    }
}
