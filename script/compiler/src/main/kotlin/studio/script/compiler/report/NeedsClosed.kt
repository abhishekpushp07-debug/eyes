package studio.script.compiler.report

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CompileOptions
import studio.script.compiler.check.WaitsFor
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleSource

/**
 * Whether some episodes of a season are settled, long before the title is released: everything they ask for is bound, or
 * stays plain text and somebody has said why. It is the rule that a release waits for, asked of these episodes alone.
 */
public object NeedsClosed {
    /** What still holds [episodes] back has the severity of an error. A title that does not compile says that first. */
    public fun problems(
        source: TitleSource,
        season: SeasonId,
        episodes: IntRange,
    ): List<Problem> {
        val written =
            source.manifest.seasons
                .find { it.id == season }
                ?.episodes
                .orEmpty()
                .associate { it.number to "seasons/$season/${it.file}" }
        val absent = episodes.filterNot(written::containsKey)
        if (episodes.isEmpty() || absent.isNotEmpty()) {
            val message = "Season $season has no episode ${absent.joinToString().ifEmpty { "in $episodes" }}"
            return listOf(Problem(ProblemCode.STORY_NEED_OPEN, Severity.ERROR, message, SourceRef("title.toml", FIRST)))
        }
        val title = Emitter.prepare(source, CompileOptions())
        val broken = title.compilation.problems.filter { it.severity == Severity.ERROR }
        return broken.ifEmpty {
            WaitsFor(
                source,
                title.seasons,
            ).problems(release = true, only = episodes.mapTo(mutableSetOf(), written::getValue))
        }
    }

    private const val FIRST = 1
}
