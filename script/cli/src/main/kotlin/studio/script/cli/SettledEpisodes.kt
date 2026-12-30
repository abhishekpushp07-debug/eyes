package studio.script.cli

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.NeedsClosed
import java.io.PrintStream

/** `10-12`, or `s2.1-3` in a title with several seasons, because each of them counts from one. */
internal data class EpisodeSpan(
    val season: String?,
    val episodes: IntRange,
) {
    companion object {
        private val written = Regex("""(?:([\w-]+)\.)?(\d{1,4})-(\d{1,4})""")

        fun of(text: String): EpisodeSpan? {
            val (season, first, last) = written.matchEntire(text)?.destructured ?: return null
            return EpisodeSpan(
                season.ifEmpty { null },
                first.toInt()..last.toInt(),
            ).takeUnless { it.episodes.isEmpty() }
        }
    }
}

/** Whether a range of episodes may go on to the phone tonight. The problems say line by line what holds it back. */
internal fun settled(
    source: TitleSource,
    span: EpisodeSpan,
    output: PrintStream,
): List<Problem> {
    val seasons = source.manifest.seasons.map { it.id }
    val season = seasons.singleOrNull { span.season == null || it.value == span.season }
    if (season == null) {
        val message = "Say which season: --episodes ${seasons.joinToString(" or ") { "$it.1-3" }}"
        return listOf(Problem(ProblemCode.STORY_NEED_OPEN, Severity.ERROR, message))
    }
    val problems = NeedsClosed.problems(source, season, span.episodes)
    val open = problems.filter { it.severity == Severity.ERROR }
    val told = if (open.isEmpty()) "are settled" else "are held back, open lines: ${open.size}"
    output.appendLine("Episodes ${span.episodes.first} to ${span.episodes.last} $told")
    return problems
}
