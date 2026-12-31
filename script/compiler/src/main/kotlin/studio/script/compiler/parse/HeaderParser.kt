package studio.script.compiler.parse

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.lex.RawLine
import studio.script.compiler.sem.plain

public data class RawHeader(
    val n: Int,
    val title: String,
    val date: String,
    val logline: String,
)

public object HeaderParser {
    private const val PARTS = 4
    private const val FIRST = 1

    public fun parse(
        lines: List<RawLine>,
        file: String,
    ): Outcome<RawHeader> {
        val first = lines.firstOrNull()
        if (first !is RawLine.Header) {
            return misplaced(file, first?.line ?: FIRST)
        }
        val duplicate = lines.asSequence().drop(FIRST).firstOrNull { it is RawLine.Header }
        if (duplicate != null) return misplaced(file, duplicate.line)
        val ref = SourceRef(file, first.line)
        val fields = first.text.split('|', limit = PARTS).map(String::trim)
        if (fields.size != PARTS) {
            return parseFailure(ProblemCode.PARSE_HEADER, ref, "Expected = EP number | title | date | logline")
        }
        val (number, title, day, logline) = fields
        val date = day.plain()
        val n = number.toIntOrNull() ?: return parseFailure(ProblemCode.PARSE_HEADER, ref, "Expected an episode number")
        if (StoryDate.parse(date) is Outcome.Err) {
            return parseFailure(ProblemCode.PARSE_TIME, ref, "Expected a valid episode date in D Mon YYYY form")
        }
        return Outcome.Ok(RawHeader(n, title, date, logline))
    }

    private fun misplaced(
        file: String,
        line: Int,
    ): Outcome.Err =
        parseFailure(ProblemCode.PARSE_HEADER_POSITION, SourceRef(file, line), "Start with exactly one episode header")
}

internal fun parseFailure(
    code: ProblemCode,
    ref: SourceRef,
    message: String,
): Outcome.Err = Outcome.Err(listOf(Problem(code, Severity.ERROR, message, ref)))
