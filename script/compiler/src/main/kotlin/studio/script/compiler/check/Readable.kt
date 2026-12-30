package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchTable

/** Did the words of one line come to a person before another line is played? */
internal sealed interface Reach {
    data object Yes : Reach

    /** Not in the world of [flags], and there is at least one more. Null when no flag tells the two apart. */
    data class Unless(
        val flags: FlagExpr?,
    ) : Reach

    data object No : Reach

    /** Too many worlds to tell them apart. Whoever asks says so, for silence would read as a yes. */
    data object Unknown : Reach
}

/** The answer of [Worlds]. [met] says that the two lines stand together in one world at all. */
internal class Verdict(
    val reach: Reach,
    val met: Boolean,
)

/**
 * Asks about one window instead of a person: could the player notice it before that line? Only the worlds in which it
 * stands open at that line count. Each line of [signs] names the windows it can show, and what is spoken aloud shows all.
 */
internal class Watched(
    val rule: String,
    val signs: Map<Speech, Set<String>>,
) {
    val rules: Set<String> = signs.values.flatten().toSet() + rule
}

/**
 * The words have to be there [by] this moment. Only the worlds count in which [asked] is played after it, and with [met]
 * only those in which the words have stood somewhere at all.
 */
internal class Judged(
    val by: Moment,
    val asked: Moment = by,
    val met: Boolean = false,
)

/** One way on which the words of a line come to somebody. */
@Suppress("LongParameterList") // One flat row for the tables that are made of it.
internal data class ReadRoad(
    val person: ContactId,
    val episode: Int,
    /** The op that brings them. `BEFORE_EPISODE` for an old conversation. */
    val pc: Int,
    /** Only with this answer to the question at [pc]. */
    val option: Int?,
    /** The branch, the answer and the window in one, as far as an answer before that op can decide it. */
    val given: FlagExpr?,
    /** The rule by which he reads along. */
    val watch: String?,
)

/** Who could know a line, and from when. Built once for a season, asked for one line at a time. */
internal class Readable(
    val talk: Talk,
) {
    constructor(
        cast: Cast,
        season: SeasonTree,
        episodes: List<LoweredEpisode>,
        watch: Map<Int, WatchTable> = emptyMap(),
        phones: PhoneCast? = null,
    ) : this(TalkReader(cast, season, watch, phones).read(episodes))

    private val roads = ReadRoads(talk)

    /** Everybody who can come to know [line], in the order in which it reaches them. */
    fun roads(line: SourceRef): List<ReadRoad> = talk.said(line).flatMap(roads::of).distinct()

    fun roads(speech: Speech): List<ReadRoad> = roads.of(speech)

    /** The same for words that stand at several places. Only the worlds count in which [asked] is played after [by]. */
    fun reaches(
        lines: Collection<Speech>,
        person: ContactId,
        by: Moment,
        asked: Moment = by,
    ): Reach = Worlds(talk, lines, person, Judged(by, asked)).verdict().reach

    /** Whether [person] has the words of [line] in every world in which [by] is played. */
    fun reaches(
        line: SourceRef,
        person: ContactId,
        by: SourceRef,
    ): Reach {
        val moment = talk.moment(by) ?: return Reach.Yes
        return Worlds(talk, talk.said(line), person, Judged(moment)).verdict().reach
    }

    /**
     * Whether [person] was there when the question at [ask] was answered for good, or read along, before [by] is played.
     * A road on which nobody has answered it by then does not count. Without such a road it is [Reach.Yes].
     */
    fun signed(
        ask: SourceRef,
        person: ContactId,
        by: SourceRef,
    ): Reach {
        val moment = talk.moment(by) ?: return Reach.Yes
        return Worlds(talk, talk.settled(ask), person, Judged(moment, met = true)).verdict().reach
    }
}
