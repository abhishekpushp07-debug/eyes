package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.bindCalls
import studio.script.compiler.bind.callProblems
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.lower.IrVerifier
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.lower.StoryData
import studio.script.compiler.lower.readBooks
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.CheckReport
import studio.script.compiler.resolve.CallResolver
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.SeasonDef
import studio.script.model.ir.SeedHistory
import java.nio.file.Path

public data class CheckedSeason(
    val tree: SeasonTree,
    val episodes: List<LoweredEpisode>,
    val report: CheckReport,
    val problems: List<Problem>,
    val books: StoryData = StoryData(),
)

public fun checkSeason(
    source: TitleSource,
    season: SeasonDef,
    strict: Boolean = false,
    authorRules: Path? = null,
): CheckedSeason {
    fun check(one: SeasonDef): CheckedSeason {
        val tree = bindSeason(source, one, strict)
        return checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)), authorRules)
    }
    // A file of the whole title may point into any season, so the others are read too, but only then.
    val others = if (source.book.isEmpty()) emptyList() else source.manifest.seasons - season
    return finishSeasons(source, listOf(check(season)) + others.map(::check)).first()
}

/**
 * The last step, with every season at hand: the files of the whole title, the tables worked out from them and the rules of
 * all phases. A season with an unreadable episode or file waits, for a rule that sees only half of it would accuse the rest.
 */
internal fun finishSeasons(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    tables: List<WriterTable<*>> = StoryTables.all.title,
    rules: SeasonRules = SeasonRules.all,
): List<CheckedSeason> {
    val read = readBooks(source, seasons, tables)
    return seasons.map { season ->
        val books = read.getOrNull()
        val whole = season.episodes.size == season.tree.episodes.size
        if (books == null || !whole || season.tree.problems.any { it.severity == Severity.ERROR }) {
            return@map season.copy(problems = (season.problems + read.problemsOrEmpty()).distinct())
        }
        val input = SeasonInput(source, season.tree, season.episodes, books)
        val made = rules.make(input, tables)
        val episodes = season.episodes.map { it.with(made.getOrNull()?.of(it.pack.header.episode) ?: it.tables) }
        val problems = season.problems + made.problemsOrEmpty() + rules.check(input.with(episodes))
        season.copy(episodes = episodes, problems = problems.distinct().withoutEchoes(), books = books)
    }
}

/** A pack that does not hold together is told only when no fault of the writer's explains it. */
private fun List<Problem>.withoutEchoes(): List<Problem> {
    val (echoes, said) = partition { it.code == ProblemCode.PACK_INVARIANT }
    return if (said.any { it.severity == Severity.ERROR }) said else said + echoes
}

/** The pack gets its tables here, once nothing can be added any more. */
private fun LoweredEpisode.with(all: StoryData): LoweredEpisode =
    if (all.packed.isEmpty() &&
        all.pictures.isEmpty()
    ) {
        this
    } else {
        copy(pack = pack.withTables(all.packed, all.pictures), tables = all)
    }

internal fun bindSeason(
    source: TitleSource,
    season: SeasonDef,
    strict: Boolean,
): SeasonTree =
    studio.script.compiler.bind.Binder
        .bind(source, SeasonAssembler.assemble(source, season, strict))

internal fun checkBoundSeason(
    source: TitleSource,
    tree: SeasonTree,
    history: Outcome<SeedHistory>,
    authorRules: Path? = null,
): CheckedSeason {
    val problems = tree.problems.toMutableList()
    problems.addAll(CallResolver.check(tree, source.manifest, source.cast))
    val episodes = verifyEpisodes(source, tree, problems, history)
    val report = CheckReport.run(source, tree, authorRules)
    problems.addAll(report.problems)
    return CheckedSeason(tree, episodes, report, problems.distinct())
}

internal fun verifyEpisodes(
    source: TitleSource,
    tree: SeasonTree,
    problems: MutableList<Problem>,
    history: Outcome<SeedHistory> = SeedBinding.compileTitle(source, listOf(tree)),
): List<LoweredEpisode> {
    problems.addAll(history.problemsOrEmpty())
    return tree.episodes.filter { it.ast != null }.mapNotNull { episode ->
        val result = Lowering.lower(source, tree, episode, history.getOrNull())
        problems.addAll(result.problemsOrEmpty())
        val lowered = result.getOrNull() ?: return@mapNotNull null
        problems.addAll(IrVerifier.verify(lowered.pack, source.cast))
        problems.addAll(lowered.callProblems(source, episode.bindings.overrides))
        lowered.bindCalls(source, Anchors(tree, episode), problems)
    }
}
