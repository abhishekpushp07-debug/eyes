package studio.engine.find

import studio.script.model.story.Spelling

/** One folded word and where it is written. */
internal class Word(
    val text: String,
    val span: Finds.Span,
)

private val segment = Regex("""\S+""")

/** Joined words such as "north-gate" fold into two and are marked together. Signs around a word are not marked. */
internal fun String.words(line: Int): List<Word> =
    segment
        .findAll(this)
        .flatMap { part ->
            val letters = part.value.indices.filter { part.value[it].isWritten() }
            val from = part.range.first + (letters.firstOrNull() ?: part.value.indices.first)
            val until = part.range.first + (letters.lastOrNull() ?: part.value.lastIndex).inc()
            Spelling.tokens(part.value).map { Word(it, Finds.Span(line, from, until)) }
        }.toList()

/** A vowel sign, or an accent that stands apart, belongs to its letter. */
private fun Char.isWritten() = isLetterOrDigit() || category in marks

private val marks =
    setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
