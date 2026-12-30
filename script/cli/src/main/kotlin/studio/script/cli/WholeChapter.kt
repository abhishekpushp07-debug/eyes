package studio.script.cli

import studio.kernel.EpisodeId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.EpisodeRef

internal const val HEAD = 1
private const val HEADER_CODE = "PARSE_HEADER"

/** The chapter in one piece, phones and all. What nobody can read is taken out, so that the rest still tells what it needs. */
internal fun DraftSource.whole(): SeasonEpisode {
    val file = "e$number.txt"
    val reading = ChapterReading(number, file)
    val ast = reading.read(lines.withNotesAbove().withHeader(number))?.copy(number = number)
    return SeasonEpisode(EpisodeRef(EpisodeId("e$number"), number, file), ast, reading.problems)
}

internal fun String.isHeaderCode(): Boolean = startsWith(HEADER_CODE)

private class ChapterReading(
    private val number: Int,
    private val file: String,
) {
    /** What the writer got wrong. A fault that only comes from taking a line out is not theirs. */
    val problems = mutableListOf<Problem>()

    tailrec fun read(lines: List<RawLine>): EpisodeAst? {
        val result = EpisodeParser.parse(lines, file).flatMap(AstBuilder::build)
        val errors = result.problemsOrEmpty().filter { it.severity == Severity.ERROR }
        // A wrong first line stops the parser, so the faults behind it come with the next reading.
        val first = problems.all { it.code.name.isHeaderCode() }
        problems.addAll(errors.filter { first || it.ref == null })
        val wrong = errors.map { it.ref?.line ?: lines.first().line }.toSet()
        val rest = lines.filterNot { it.line in wrong }.withHeader(number)
        val ast = result.getOrNull()
        return if (ast != null || rest == lines) ast else read(rest)
    }
}

/** A note between a question and its answers would cut them apart. The check names it; here it goes above the question. */
private fun List<RawLine>.withNotesAbove(): List<RawLine> {
    val result = mutableListOf<RawLine>()
    var question: Int? = null
    forEachIndexed { index, line ->
        val above = question
        val between =
            line is RawLine.Note && asSequence().drop(index).firstOrNull { it !is RawLine.Note } is RawLine.Option
        if (between && above != null) {
            result.add(above, line)
            question = above.inc()
        } else {
            result.add(line)
            if (line is RawLine.Prompt) question = result.lastIndex
        }
    }
    return result
}

private fun List<RawLine>.withHeader(number: Int): List<RawLine> =
    if (firstOrNull() is RawLine.Header) {
        this
    } else {
        listOfNotNull(Lexer.lex("= EP $number | - | 1 Jan 2000 | -", HEAD)) + this
    }
