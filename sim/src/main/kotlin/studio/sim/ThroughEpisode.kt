package studio.sim

import studio.engine.vm.Input
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack

/** A season that came to no end. Its [seed] alone plays it again, without the seasons before it. */
public data class StuckSeason(
    val seed: Long,
    val line: Int?,
    val why: String,
)

/** An answer that nobody gave although its question was asked: the line of the question, and its place below it from one. */
public data class OpenAnswer(
    val line: Int,
    val answer: Int,
)

/** What came of one episode in all the seasons that [entered] it: lines of its script and never a word of the story. */
public data class EpisodeThrough(
    /** As in the names a writer reads, such as `s1.e3`. */
    val name: String,
    val entered: Int,
    val stuck: List<StuckSeason>,
    val unseen: List<Int>,
    val unanswered: List<OpenAnswer>,
) {
    val ended: Int get() = entered - stuck.size
}

/**
 * Seasons of robots that stop after episode [through]. What comes after it is not played and not counted. There were
 * [seasons] of them from one [seed], and never "all".
 */
public data class ThroughEpisode(
    val title: String,
    val seasons: Int,
    val seed: Long,
    val episodes: List<EpisodeThrough>,
    val open: OpenPlaces,
) {
    val through: Int get() = episodes.size

    /** Everything that is not finished, in sentences. Rules that broke are only counted. */
    val unfinished: List<String> get() = episodes.mapNotNull { it.standstill() } + open.story
}

/** What still has to be done before these seasons are finished, in sentences that name places. */
public data class OpenPlaces(
    /** For the writer: what nobody enters or gives, what is not fair, and a list of closed places that is not true. */
    val story: List<String>,
    /** For us: seasons that broke a rule although each of them came to its end. */
    val broken: SimulationFailures,
)

/** One title up to the last of [episodes], with everything that can go wrong in the seasons of a round. */
internal class RobotRound(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
    private val playtest: Playtest = Playtest(title, episodes, emptyList()),
) {
    /** [closed] places of later episodes wait for their turn. [torn] is one more kind of a broken rule. */
    fun play(
        request: SimRequest,
        closed: Set<String> = emptySet(),
        torn: Int = NONE,
    ): ThroughEpisode {
        // No robot knows what others did before it. So the seed of a season is enough to play it again.
        val result = playtest.run(request.runs, request.seed, mix = PolicyMix.alone())
        val later = title.manifest.seasons.flatMap { season -> season.episodes.map { "${season.id}.e${it.number}" } }
        val shut = closed.filterTo(mutableSetOf()) { it.substringBefore(':') !in later.drop(episodes.size) }
        val unfair = FairMedia(title, episodes).unfair(request.runs, request.seed)
        val broken = result.failures.copy(rules = result.failures.rules + torn)
        val open = OpenPlaces(result.openPlaces(episodes, shut) + unfair, broken)
        return ThroughEpisode(title.manifest.id.value, request.runs, request.seed, result.through(episodes), open)
    }
}

internal fun PlaytestResult.through(played: List<LoweredEpisode>): List<EpisodeThrough> =
    played.mapIndexed { index, episode ->
        val never =
            content[index]
                .run { dead + rare }
                .filter { it.file == episode.script }
                .flatMap { it.lines }
                .toSortedSet()
        val stuck = report.failures.filter { it.episode == index.inc() }.map { it.stuck(episode) }
        val entered = report.stops[index].values.sum()
        EpisodeThrough(episode.pack.address, entered, stuck, never.toList(), ungiven(index, episode))
    }

internal fun FailedRun<Input>.stuck(episode: LoweredEpisode): StuckSeason {
    val why =
        when (stop) {
            Stop.SOFT_LOCK -> "there is nothing left to do"
            Stop.BUDGET -> "it never comes to an end"
            else -> "the engine gave up"
        }
    return StuckSeason(seed, diagnosis?.location?.let { episode.line(it.op) }, why)
}

/**
 * Why a season played by the robot is not finished yet: somebody got stuck, a passage nobody entered, an option nobody
 * could give. A sentence names a place in the script and never a word of the story.
 *
 * [closed] are places the writer shut on purpose, as `s1.e4:120`. One that is entered after all is named too, and one that
 * is no line of a played episode, so that the list cannot rot.
 */
internal fun PlaytestResult.unfinished(
    played: List<LoweredEpisode>,
    closed: Set<String> = emptySet(),
): List<String> = through(played).mapNotNull { it.standstill() } + openPlaces(played, closed)

internal fun EpisodeThrough.standstill(): String? =
    "$name: ${stuck.size} of $entered seasons got stuck".takeIf { stuck.isNotEmpty() }

internal fun PlaytestResult.openPlaces(
    played: List<LoweredEpisode>,
    closed: Set<String> = emptySet(),
): List<String> {
    val places =
        played.map { episode ->
            episode.sources.refs
                .filter { it.file == episode.script }
                .mapTo(sortedSetOf()) { it.line }
        }
    val lines = played.zip(places).flatMap { (episode, own) -> own.map { "${episode.pack.address}:$it" } }
    return (closed - lines.toSet()).map {
        "$it is said to be closed, and it is no line of an episode that was played"
    } +
        through(played).zip(places).flatMap { (episode, own) ->
            val name = episode.name
            val shut = own.filter { "$name:$it" in closed }
            (episode.unseen - shut.toSet()).map { "$name:$it is never entered" } +
                (shut - episode.unseen.toSet()).map { "$name:$it is said to be closed, and somebody came there" } +
                episode.unanswered.map { "$name:${it.line}, option ${it.answer} is never given" }
        }
}

/** Only questions that were asked: behind a passage nobody entered every option is missing for that one reason. */
private fun PlaytestResult.ungiven(
    index: Int,
    episode: LoweredEpisode,
): List<OpenAnswer> =
    episode.pack.ops.withIndex().flatMap { (pc, op) ->
        val question = (op as? Op.Ask)?.interaction?.takeIf { report.ops[index][pc] } ?: return@flatMap emptyList()
        val counts = episodes[index].coverage.options
        counts.keys
            .filter { it.interaction == question && counts[it] == NONE }
            .map { OpenAnswer(checkNotNull(episode.line(pc)), it.option.inc()) }
    }

/** The episode in names that a writer reads, such as `s1.e3`. */
internal val EpisodePack.address: String get() = "${header.season}.e${header.episode}"

/** Its own script. What a book lays into the evening, such as a sealed envelope, stands in another file. */
internal val LoweredEpisode.script: String? get() = sources.refs.lastOrNull()?.file

/** Where [pc] stands in the script. An envelope stands on the line that it is opened for. */
internal fun LoweredEpisode.line(pc: Int): Int? =
    sources.refs
        .takeIf { pc in it.indices }
        ?.drop(pc)
        ?.find { it.file == script }
        ?.line

private const val NONE = 0
