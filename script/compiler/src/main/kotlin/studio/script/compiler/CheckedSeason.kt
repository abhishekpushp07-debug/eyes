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
import studio.script.compiler.book.TimelineBook
import studio.script.compiler.book.TimelineStep
import studio.script.compiler.check.NightAsk
import studio.script.compiler.check.Nights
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
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.SeasonDef
import studio.script.model.ir.SeedHistory
import studio.script.model.story.SuspectBook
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
    // A file of the whole title may point into any season, so the others are read too, but only then.
    val others = if (source.book.isEmpty()) emptyList() else source.manifest.seasons - season
    val times = TimelineStep.of(source, (listOf(season) + others).map { bindSeason(source, it, strict) })
    return times
        .finish { checkBoundSeason(source, it, SeedBinding.compileTitle(source, listOf(it)), authorRules) }
        .first()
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
    times: TimelineBook? = null,
): List<CheckedSeason> {
    val nights = askAtNight(source, seasons, tables)
    val asked = nights.getOrNull() ?: return seasons.map { it.with(nights.problemsOrEmpty()) }
    val read = readBooks(source, asked, tables)
    return asked.map { season ->
        val books = read.getOrNull()
        if (books == null || season.isBroken) {
            return@map season.with(read.problemsOrEmpty())
        }
        val input = SeasonInput(source, season.tree, season.episodes, books, times, asked.before(season, source))
        val made = rules.make(input, tables)
        val episodes = season.episodes.map { it.with(made.getOrNull()?.of(it.pack.header.episode) ?: it.tables) }
        val named = made.problemsOrEmpty() + rules.check(input.with(episodes))
        val problems = season.problems.besides(named) + named
        season.copy(episodes = episodes, problems = problems.distinct().withoutEchoes(), books = books)
    }
}

private fun List<CheckedSeason>.before(
    season: CheckedSeason,
    source: TitleSource,
): List<LoweredEpisode>? {
    val ids =
        source.manifest.seasons
            .map { it.id }
            .takeWhile { it != season.tree.season.id }
    val there = filter { it.tree.season.id in ids }
    return there.flatMap { it.episodes }.takeIf { there.size == ids.size }
}

private fun CheckedSeason.with(more: List<Problem>) = copy(problems = (problems + more).distinct())

/** A fault that only the finished pack shows has no line. It speaks when no rule could say where it comes from. */
private fun List<Problem>.besides(named: List<Problem>): List<Problem> =
    if (named.none { it.severity == Severity.ERROR }) {
        this
    } else {
        filterNot { it.code == ProblemCode.PACK_INVARIANT && it.ref == null }
    }

/** Every evening but the last ends with the question of the night, if the title has one. The files are read again after it. */
private fun askAtNight(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    tables: List<WriterTable<*>>,
): Outcome<List<CheckedSeason>> {
    if (SuspectBook.TABLE.name !in source.book || seasons.any { it.isBroken }) return Outcome.Ok(seasons)
    return readBooks(source, seasons, tables).flatMap { books ->
        val book = checkNotNull(books.of(SuspectBook.TABLE))
        val asked =
            seasons.map { season ->
                val history = SeedBinding.compileTitle(source, listOf(season.tree)).getOrNull()
                val lowering = SeasonLowering(source, season.tree, history)
                Nights(source, season.episodes, book)
                    .ask { evening, nights -> lowering.again(evening, nights, season.problems) }
                    .map { season.copy(episodes = it) }
            }
        val problems = asked.flatMap { it.problemsOrEmpty() }
        if (problems.isEmpty()) Outcome.Ok(asked.mapNotNull { it.getOrNull() }) else Outcome.Err(problems)
    }
}

/** A rule that sees only half of a season would accuse the rest. */
private val CheckedSeason.isBroken: Boolean
    get() = episodes.size != tree.episodes.size || tree.problems.any { it.severity == Severity.ERROR }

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
    problems.addAll(CallResolver.check(tree, source))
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
    val lowering = SeasonLowering(source, tree, history.getOrNull())
    return tree.episodes.filter { it.ast != null }.mapNotNull { lowering.lower(it, problems) }
}

/** An evening from its script to the instructions, with everything that is checked on it alone. */
private class SeasonLowering(
    private val source: TitleSource,
    private val tree: SeasonTree,
    private val history: SeedHistory?,
) {
    fun lower(
        episode: SeasonEpisode,
        problems: MutableList<Problem>,
        nights: List<NightAsk> = emptyList(),
    ): LoweredEpisode? {
        val result = Lowering.lower(source, tree, episode, history, nights)
        problems.addAll(result.problemsOrEmpty())
        val lowered = result.getOrNull() ?: return null
        problems.addAll(IrVerifier.verify(lowered.pack, source.cast))
        problems.addAll(lowered.callProblems(source, episode.bindings.overrides))
        return lowered.bindCalls(source, Anchors(tree, episode), problems)
    }

    /** Lowered anew with the questions of its night. What is only a warning, and all that is [known], was told before. */
    fun again(
        evening: LoweredEpisode,
        nights: List<NightAsk>,
        known: List<Problem>,
    ): Outcome<LoweredEpisode> {
        val problems = mutableListOf<Problem>()
        val lowered = lower(tree.episodes.first { it.number == evening.pack.header.episode }, problems, nights)
        val wrong = problems.filter { it.severity == Severity.ERROR && it !in known }
        return if (lowered == null || wrong.isNotEmpty()) Outcome.Err(wrong) else Outcome.Ok(lowered)
    }
}
