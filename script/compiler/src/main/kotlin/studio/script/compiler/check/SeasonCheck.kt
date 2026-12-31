package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.SoundMaker
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.makeCredits
import studio.script.compiler.bind.makeEndings
import studio.script.compiler.bind.makeSeals
import studio.script.compiler.bind.makeSuspects
import studio.script.compiler.bind.makeThreads
import studio.script.compiler.bind.story.PhotoCheck
import studio.script.compiler.bind.threadProblems
import studio.script.compiler.book.TimelineAnswerCheck
import studio.script.compiler.book.TimelineBook
import studio.script.compiler.book.placeNameProblems
import studio.script.compiler.film.Films
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.StoryData
import studio.script.compiler.paper.PaperRules
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.story.StoryTable
import java.io.IOException

/**
 * A season with everything the studio knows about it: what was written ([tree]), what each episode plays ([episodes], with
 * the line of every instruction and the tables beside it) and the [books] of the title. Every episode of the season is here.
 */
@Suppress("LongParameterList") // Whoever has only the season itself leaves the others out.
public class SeasonInput internal constructor(
    public val source: TitleSource,
    public val tree: SeasonTree,
    public val episodes: List<LoweredEpisode>,
    public val books: StoryData = StoryData(),
    internal val times: TimelineBook? = null,
    /** The seasons before this one. Null when somebody checks one season alone and they are not at hand. */
    internal val earlier: List<CheckedSeason>? = null,
) {
    internal fun with(episodes: List<LoweredEpisode>) = SeasonInput(source, tree, episodes, books, times, earlier)
}

/** One rule of the story. It sees the whole season at once, with the tables of the makers in each pack, and names the line that breaks it. */
internal fun interface SeasonCheck {
    fun check(input: SeasonInput): List<Problem>
}

/** Tables nobody writes by hand: what a phase works out from the script and its rows. They go into the packs beside the written ones. */
internal fun interface TableMaker {
    fun make(
        input: SeasonInput,
        into: MadeTables,
    )
}

/** Takes what the makers work out, once for each table of an episode. */
internal class MadeTables(
    season: SeasonInput,
) {
    private val written = season.episodes.associate { it.pack.header.episode to it.tables }
    private val made = mutableMapOf<Int, StoryData>()

    fun <T : Any> put(
        episode: Int,
        table: StoryTable<T>,
        value: T,
    ) {
        val before = made[episode] ?: checkNotNull(written[episode]) { "No episode $episode" }
        made[episode] = before.with(table, value)
    }

    fun of(episode: Int): StoryData? = made[episode]
}

/** Everything the phases add to the compiler after an episode has its instructions. */
internal class SeasonRules(
    private val checks: List<SeasonCheck>,
    private val makers: List<TableMaker>,
) {
    fun check(input: SeasonInput): List<Problem> = checks.flatMap { rule -> guarded { rule.check(input) }.reported() }

    /** The parts of the [shared] files stand in the packs before a maker adds its own. */
    fun make(
        input: SeasonInput,
        shared: List<WriterTable<*>> = emptyList(),
    ): Outcome<MadeTables> {
        val made = MadeTables(input)
        val makers = shared.map { TableMaker(it::share) } + makers
        val problems = makers.flatMap { maker -> guarded { maker.make(input, made) }.problemsOrEmpty() }
        return if (problems.isEmpty()) Outcome.Ok(made) else Outcome.Err(problems)
    }

    private fun Outcome<List<Problem>>.reported() = getOrNull().orEmpty() + problemsOrEmpty()

    /** A rule that breaks must not take the compiler with it. Its own words may quote the story, so they stay out. */
    private fun <T> guarded(run: () -> T): Outcome<T> =
        try {
            Outcome.Ok(run())
        } catch (error: RuntimeException) {
            broken(error)
        } catch (error: IOException) {
            broken(error)
        } catch (error: NotImplementedError) {
            broken(error)
        }

    private fun broken(error: Throwable): Outcome.Err {
        val at = error.stackTrace.firstOrNull { it.className.startsWith("studio.") }
        val place = at?.let { "${it.fileName}:${it.lineNumber}" }.orEmpty()
        val message = "A rule of the studio broke: ${error.javaClass.simpleName} at $place. The story may be right."
        return Outcome.Err(listOf(Problem(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, message)))
    }

    companion object {
        /** A phase adds its one line under its own number and nothing else. */
        private val rules =
            listOf<SeasonCheck>(
                // 51
                FairPlay,
                Continuity,
                AnswerFiles,
                AnswerHands,
                LongFilms,
                // 52
                PhoneCheck,
                SameCheck,
                // 53
                WatchBooks,
                WatcherQuoteCheck,
                Channels,
                FairWatch,
                DeviceMinutes,
                // 54
                SeasonCheck { Films.check(it) },
                // 57
                // 58
                PhotoCheck,
                ExamCheck,
                LockCheck,
                // 59
                PaperRules,
                // 61
                LedgerBooks,
                // 62
                SoundRules,
                // 63
                SocialRules,
                PictureRules,
                FeedCrop,
                SocialFairPlay,
                StreamRules,
                EditRules,
                FindRules,
                // 64
                PinSourceCheck,
                // 65
                SeasonCheck(::fieldProblems),
                ActionCheck, // 66
                SilenceCheck, // 63
                // 67
                SeasonCheck { TwoPlacesCheck(it, it.times).check() },
                SeasonCheck { TimelineAnswerCheck(it, it.times).check() },
                SeasonCheck(::placeNameProblems),
                // 68
                PlaceRules,
                // 70
                SittingCheck,
                // 71
                ClauseCheck,
                SpeechCheck,
                QuotedBackCheck,
                // 72
                SeasonCheck { caseProblems(it.source, it.tree, it.episodes, it.sealed()) },
                SeasonCheck(::sealProblems),
                SeasonCheck(::threadProblems),
                // 73
                SeasonCheck(::endingProblems),
                // 74
            )

        /** The same, for tables that are worked out. */
        private val derived =
            listOf<TableMaker>(
                PhoneTurnsMaker, // 52
                // 53
                WatchBooks,
                Channels,
                // 54
                TableMaker(Films::make),
                // 57
                // 58
                // 59
                // 61
                LedgerBooks,
                EarlierPapers,
                // 62
                SoundMaker,
                // 63
                SocialEvenings,
                StreamCounts,
                // 64
                // 65
                TableMaker(::fieldTables),
                // 67
                // 68
                PlaceRules,
                // 70
                // 71
                // 72
                TableMaker(::makeSeals),
                TableMaker(::makeThreads),
                TableMaker(::makeSuspects),
                // 73
                TableMaker(::makeEndings),
                TableMaker(::makeCredits),
            )

        val all = SeasonRules(rules, derived)
    }
}
