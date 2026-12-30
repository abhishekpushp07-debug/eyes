package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_CLAUSE_INVALID
import studio.kernel.SourceRef
import studio.script.compiler.bind.ClauseBinding
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.invalid
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.question

/** A form that nobody can fill in, or that says something its question does not do. */
internal object ClauseCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            val written = episode.tables.of(Clauses.TABLE) ?: return@flatMap emptyList()
            val script = input.tree.episodes.first { it.number == episode.pack.header.episode }
            val forms = written.value.toList()
            forms.flatMapIndexed { row, (id, form) ->
                val others = forms.take(row).map { (_, other) -> other }
                val at = { key: String -> written.at("${Clauses.TABLE.name}.$id$key") }
                FormRules(episode.pack, form, others, at).check().ifEmpty {
                    val asked = script.bindings.overrides.choices[episode.sources.refs[form.at.pc]]
                    answers(episode.pack, form, asked, at(".clauses"))
                }
            }
        }

    /** A form in order is held against the answers. What is wrong with one is told where the answers are written. */
    private fun answers(
        pack: EpisodePack,
        form: Statement,
        asked: InteractionBinding?,
        at: SourceRef,
    ): List<Problem> {
        val question = pack.question(form.at)?.let(pack.interactions::getOrNull) ?: return emptyList()
        return PageRules(
            form,
            question,
            asked?.onTimeout,
        ) { invalid(asked?.block?.ref ?: at, it, BIND_CLAUSE_INVALID) }.check()
    }
}

/** A form, the question it lies at and the others of the evening. [at] is the line of a key, `.rules[0].why`. */
internal class FormRules(
    private val pack: EpisodePack,
    private val form: Statement,
    /** The forms above this one, of the same evening. */
    private val others: List<Statement>,
    private val at: (String) -> SourceRef,
) {
    private val reply = form.kind == Statement.Kind.REPLY

    fun check(): List<Problem> =
        listOfNotNull(question(), paper(), namesake()) + RowRules(form).faults().map { (key, text) -> fault(key, text) }

    private fun question(): Problem? {
        val ask = pack.question(form.at) ?: return fault(".at", "at is the start of a question")
        val question = pack.interactions[ask]
        val opens = question.present == Presentation.TOOL && question.tool == ClauseBinding.toolOf(form.kind)
        return when {
            others.any {
                it.at == form.at
            } -> {
                fault(".at", "Another form lies in front of this question. One question has one page")
            }

            !opens -> {
                fault(
                    ".at",
                    "This question does not open the form. Give it a [[choice]] with targets and no other tool",
                )
            }

            else -> {
                null
            }
        }
    }

    private fun paper(): Problem? =
        when {
            !reply && form.paper == null -> {
                fault(".kind", "A statement becomes a paper. Add paper = { id = \"..\", title = \"..\", by = \"..\" }")
            }

            !reply && form.words != null -> {
                fault(".words", "words is for a reply. A statement has places")
            }

            reply && form.paper != null -> {
                fault(".paper", "A reply is sent like any message and becomes no paper")
            }

            reply && form.pen -> {
                fault(".pen", "A reply is typed. A word taken back leaves no trace")
            }

            else -> {
                null
            }
        }

    /** A quotation finds a paper by its id, and he would be read a sentence of the wrong one. */
    private fun namesake(): Problem? {
        val id = form.paper?.id?.takeIf { id -> others.any { it.paper?.id == id } } ?: return null
        return fault(
            ".paper.id",
            "Another paper of this evening is called \"$id\" too. A quotation could not tell them apart",
        )
    }

    private fun fault(
        path: String,
        text: String,
    ): Problem = invalid(at(path), text, BIND_CLAUSE_INVALID)
}
