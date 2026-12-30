package studio.script.compiler.bind

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.check.RowRules
import studio.script.model.ir.Target
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine

/**
 * The forms of a binding file, each at the question it is laid in front of. They are read here only as far as a question
 * needs them: what is wrong inside one is told by [StoryReader], every fault at its own line.
 */
internal class ClauseBinding(
    private val anchors: Anchors,
    file: BindingFile,
) {
    /** [statement] is null when the rows cannot be read. */
    class Form(
        val tool: String,
        val statement: Statement?,
    )

    private val forms: Map<SourceRef, Form> =
        (
            file.story
                ?.source
                ?.data
                ?.get(Clauses.TABLE.name) as? JsonObject
        ).orEmpty()
            .values
            .filterIsInstance<JsonObject>()
            .mapNotNull { row -> question(row)?.let { it to form(row) } }
            .toMap()

    fun at(question: Item): Form? = forms[question.ref]

    /** A question with a form opens it, unless a keyword or the writer names another tool. */
    fun opened(block: BindingBlock): BindingBlock {
        val question = anchors.choice(block).getOrNull() as? Item.Choice ?: return block
        val form = at(question) ?: return block
        if (anchors.tree.vocab.toolFor(question.prompt) != null) return block
        val opens = mapOf("present" to "tool", "tool" to form.tool).mapValues { (_, word) -> JsonPrimitive(word) }
        return BindingBlock(JsonObject(opens + block.data), block.ref)
    }

    /** Whether the answers are pages. `clauses(..)` without a form too: whoever lost the form has to hear of that and of nothing else. */
    fun answers(
        choice: InteractionBinding,
        tool: String?,
    ): Boolean {
        val asked = { option: OptionBinding -> option.targets.any { it.trim().startsWith(CLAUSES) } }
        return tool in tools || (tool == null && choice.options.values.any(asked))
    }

    fun targets(choice: InteractionBinding): Outcome<Map<Int, List<Target>>> {
        val ref = choice.block.ref
        val form = at(choice.item)
        if (form == null) {
            val text =
                "This question opens a page to write on. " +
                    "Lay a form in front of it, [statements.<id>] with the same at"
            return Outcome.Err(listOf(invalid(ref, text, ProblemCode.BIND_CLAUSE_INVALID)))
        }
        val statement = form.statement?.takeIf { RowRules(it).faults().isEmpty() } ?: return Outcome.Ok(emptyMap())
        return ClauseTargets(statement, ref).resolve(choice.options)
    }

    private fun question(row: JsonObject): SourceRef? {
        val at = (row["at"] as? JsonPrimitive)?.content ?: return null
        return anchors.at(at, SourceRef(anchors.episode.entry.file, FIRST)).getOrNull()?.ref
    }

    private fun form(row: JsonObject): Form {
        val written = (row["kind"] as? JsonPrimitive)?.content
        val kind =
            Statement.Kind.entries.find { it.name.equals(written, ignoreCase = true) } ?: Statement.Kind.STATEMENT
        // Its question has no number yet, and who prints the paper is not asked here.
        val line = StoryLine(anchors.tree.season.id, anchors.episode.number, FIRST)
        val rows = row - "paper" + ("at" to Json.encodeToJsonElement(StoryLine.serializer(), line))
        return Form(toolOf(kind), decodeAt(Statement.serializer(), JsonObject(rows), "").value)
    }

    companion object {
        private val tools: Set<String> =
            Statement.Kind.entries
                .map(::toolOf)
                .toSet()

        fun toolOf(kind: Statement.Kind): String =
            when (kind) {
                Statement.Kind.STATEMENT -> "statement"
                Statement.Kind.REPLY -> "words"
            }

        private const val FIRST = 1
    }
}
