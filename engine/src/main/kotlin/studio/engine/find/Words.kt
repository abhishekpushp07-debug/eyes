package studio.engine.find

import studio.kernel.Fold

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
            val letters = part.value.indices.filter { part.value[it].isLetterOrDigit() }
            val from = part.range.first + (letters.firstOrNull() ?: part.value.indices.first)
            val until = part.range.first + (letters.lastOrNull() ?: part.value.lastIndex).inc()
            Fold.tokens(part.value).map { Word(it, Finds.Span(line, from, until)) }
        }.toList()
