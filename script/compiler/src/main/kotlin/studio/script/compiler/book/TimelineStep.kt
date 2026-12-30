package studio.script.compiler.book

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.finishSeasons
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.story.TimelineTable

/** `book/timeline.toml` on its way through the compiler: its papers go in before the scripts are lowered, its tables after. */
internal class TimelineStep private constructor(
    private val source: TitleSource,
    private val bound: List<SeasonTree>,
    private val book: TimelineBook?,
    private val problems: List<Problem> = emptyList(),
) {
    val trees: List<SeasonTree> get() = book?.let { bound.map(it::papers) } ?: bound

    /** Every season by [check], with the tables of the book in it, and then the last step of them all. */
    fun finish(check: (SeasonTree) -> CheckedSeason): List<CheckedSeason> {
        val seasons = trees.map(check)
        val told =
            seasons.map { season ->
                season.copy(
                    episodes = season.episodes.map(::with),
                    problems = (season.problems + problems).distinct(),
                )
            }
        return finishSeasons(source, told, times = book)
    }

    private fun with(episode: LoweredEpisode): LoweredEpisode =
        if (book == null) episode else episode.copy(pack = book.bind(episode.pack))

    companion object {
        /** A season that cannot be read waits with its book, or each fact would be accused of what the script did. */
        fun of(
            source: TitleSource,
            trees: List<SeasonTree>,
        ): TimelineStep {
            val path = source.book[TimelineTable.TABLE.name]
            val broken = trees.any { tree -> tree.problems.any { it.severity == Severity.ERROR } }
            if (path == null || broken) return TimelineStep(source, trees, null)
            val read =
                when (val toml = TomlSource.read(path)) {
                    is Outcome.Err -> toml
                    is Outcome.Ok -> TimelineBook.read(toml.value, source, trees, source.fileDeclarations().getOrNull())
                }
            val problems = read.problemsOrEmpty().map { it.copy(ref = it.ref?.copy(file = TimelineBook.FILE)) }
            return TimelineStep(source, trees, read.getOrNull(), problems)
        }
    }
}
