package studio.panel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.seal.BuildMark

/** What can be said of a player at one line, or in one episode. A player says each thing once, however often he did it. */
@Serializable
public sealed interface PanelFact {
    @Serializable
    @SerialName("loss")
    public enum class Loss : PanelFact {
        /** Any of the others: here the story lost him, for a while or for good. */
        ANY,

        /** He was last seen here, and [PanelReport.SILENT_DAYS] days later or more he handed in a file and was no further. */
        SILENT,
        LONGER,
        DAY,

        /** "This lost me." */
        SAID_SO,
    }

    @Serializable
    @SerialName("because")
    public data class Because(
        val why: LostWhy,
    ) : PanelFact

    @Serializable
    @SerialName("missed")
    public data class Missed(
        val how: MissKind,
        val option: Int? = null,
    ) : PanelFact

    /** With the number of the hint that rescued him, or zero. */
    @Serializable
    @SerialName("solved")
    public data class Solved(
        val hint: Int,
    ) : PanelFact

    /** The app, an update or the save gave way under him here. That is ours, and never something he got wrong. */
    @Serializable
    @SerialName("broke")
    public data class Broke(
        val how: BrokenHow,
    ) : PanelFact

    /** He tried, and no right answer of his is known: used up, left alone, not told, or he is still at it. */
    @Serializable
    @SerialName("unsolved")
    public data object Unsolved : PanelFact

    @Serializable
    @SerialName("finished")
    public data object Finished : PanelFact

    /** One of the three questions after an episode. Without an [answer] he passed it by. */
    @Serializable
    @SerialName("said")
    public data class Said(
        val question: AfterQuestion,
        val answer: AfterAnswer?,
    ) : PanelFact
}

public data class PanelEpisode(
    val season: Int,
    val episode: Int,
)

/** The road of one player, in the order in which he went it. It exists only with his written yes to exactly this. */
public class PanelRoad internal constructor(
    public val mark: BuildMark,
    public val records: List<PanelRecord>,
)

/**
 * What the writer may know. Counts stand over at least five players, and where fewer have been there stands nothing: a
 * line without counts is one that has "too few players", and there is no way to ask it for a number.
 */
public class PanelReport private constructor(
    /** Counted over the players who came as far as the line. In the order of the story. */
    public val lines: Map<PanelLine, GroupCounts<PanelFact>?>,
    /**
     * Counted over the players who opened the episode, for each edition by itself, at its line 0. A number over two of
     * them, minus the lines of the one, would tell what the few did who had the other.
     */
    public val episodes: Map<PanelLine, GroupCounts<PanelFact>?>,
    public val roads: List<PanelRoad>,
    /** What players wrote to the writer and ticked. It carries no mark. */
    public val words: List<PanelWords>,
    /** For each player who is counted the day of his newest file, and nothing for one that does not say it. */
    public val handed: List<PanelDay?>,
) {
    /** Where the story loses most of its players, the worst line first. */
    public fun worst(most: Int): List<PanelLine> =
        lines.entries
            .mapNotNull { (at, counts) -> counts?.let { at to it } }
            .filter { (_, counts) -> PanelFact.Loss.ANY in counts.answers }
            .sortedWith(
                compareByDescending<Pair<PanelLine, GroupCounts<PanelFact>>> { it.second.of(PanelFact.Loss.ANY) }
                    .thenByDescending { it.second.of(PanelFact.Loss.SILENT) },
            ).take(most)
            .map { it.first }

    public companion object {
        public const val SILENT_DAYS: Int = 14
        private val storyOrder =
            compareBy<PanelLine>({ it.season }, { it.episode }, { it.edition }, { it.line })

        /**
         * [files] in any order. Several with one mark are one player. One line of a script can be several operations:
         * [place] brings them together before anybody is counted, because counts cannot be added.
         */
        public fun of(
            files: List<PanelFile>,
            place: (PanelLine) -> PanelLine = { it },
        ): PanelReport {
            val people = files.groupBy { it.mark }.values.map { Player(it, place) }
            val shut = people.filter { it.yes.counts != null && it.yes.road == null }
            return of(
                people,
                shut.flatMap { it.episodes }.distinct().associateWith { Evenings.of(shut, it).told().first },
            )
        }

        /** The same, when it is known what may be counted of those who keep their road to themselves: [shut]. */
        internal fun of(
            people: List<Player>,
            shut: Map<PanelLine, Evenings>,
        ): PanelReport {
            val counted = people.filter { it.yes.counts != null }
            val open = counted.filter { it.yes.road != null }
            val episodes = (shut.keys + open.flatMap { it.episodes }).sortedWith(storyOrder)
            val both = episodes.associateWith { Both(shut[it] ?: Evenings(), Evenings.of(open, it)) }
            return PanelReport(
                both.flatMap { (episode, two) -> two.lines().mapKeys { episode.copy(line = it.key) }.toList() }.toMap(),
                both.mapValues { it.value.whole() },
                open.map { PanelRoad(it.mark, it.records) },
                people.flatMap { it.words },
                counted.map { it.handed },
            )
        }
    }
}

/** Those who keep their road to themselves, and those whose road stands beside the counts. */
private class Both(
    private val shut: Evenings,
    private val open: Evenings,
) {
    fun lines(): Map<Int, GroupCounts<PanelFact>?> =
        (shut.troubled + open.troubled).sorted().associateWith { Evenings.over(shut.at(it), open.at(it)) }

    fun whole(): GroupCounts<PanelFact>? = Evenings.over(shut.whole(), open.whole())
}

/** The episode this line stands in, in the edition it was counted in. */
internal val PanelLine.whole: PanelLine get() = copy(line = WHOLE)

private const val WHOLE = 0

/** Everything of one player, from however many files he handed in. */
internal class Player(
    files: List<PanelFile>,
    private val place: (PanelLine) -> PanelLine = { it },
) {
    val mark = files.first().mark
    val yes = PanelYes.last(files.map { it.yes })
    val handed = files.mapNotNull { it.paper.handed }.maxOrNull()

    /** Each file holds everything he had not deleted by then. What only an older one says he has taken back since. */
    private val newest = files.filter { it.paper.handed == handed }
    val records = newest.flatMap { it.records }.distinct().sortedBy { it.day }
    val words = newest.flatMap { it.words }.filter { it.ticked }.distinct()
    private val finished = records.filterIsInstance<PanelRecord.Finished>().map { it.at.whole }.toSet()

    /** Every edition of an episode that he has been in. */
    val episodes: Set<PanelLine> = records.map { it.at.whole }.toSet()

    /**
     * Nobody is judged in the middle of an evening. He is through with an [episode] at its end, when he has gone on, or
     * when nothing has come from him for so long that nobody waits any more.
     */
    fun isThrough(
        episode: PanelLine,
        today: PanelDay,
    ): Boolean {
        if (episode !in episodes) return false
        val last = records.last()
        return episode in finished || last.at.whole != episode || today isLongAfter last.day
    }

    /** Whoever handed in sooner after he had opened the [episode] cannot have been silent, and everybody can work that out. */
    fun hadTime(episode: PanelLine): Boolean {
        val here = records.filter { it.at.whole == episode }
        return (handed ?: here.last().day) isLongAfter here.first().day
    }

    /** The last line he came to. Whoever finished has every line behind him. */
    fun farthest(episode: PanelLine): Int =
        if (episode in
            finished
        ) {
            Int.MAX_VALUE
        } else {
            records.filter { it.at.whole == episode }.maxOf { place(it.at).line }
        }

    fun facts(isSilenceTold: Boolean = true): Map<PanelLine, Set<PanelFact>> {
        val facts = records.groupBy({ place(it.at) }, { it.facts() }).mapValues { it.value.flatten().toMutableSet() }
        if (isSilenceTold) {
            silentAt()?.let { facts.getValue(it).addAll(listOf(PanelFact.Loss.SILENT, PanelFact.Loss.ANY)) }
        }
        for (all in facts.values) {
            if (all.isTriedInVain()) all.add(PanelFact.Unsolved)
            if (all.isOurFault()) all.removeAll { it is PanelFact.Loss }
        }
        return facts.filterValues { it.isNotEmpty() }
    }

    fun said(episode: PanelLine): Set<PanelFact> {
        val answers = records.filterIsInstance<PanelRecord.Answer>().filter { it.at.whole == episode }
        return answers.map { PanelFact.Said(it.question, it.answer) }.toSet() +
            setOf(PanelFact.Finished).filter { episode in finished }
    }

    /** Only what he hands in later can say that he went no further. An old file knows nothing of the days after it. */
    private fun silentAt(): PanelLine? {
        val last = records.lastOrNull() ?: return null
        val isThere = finished.any { it.season == last.at.season && it.episode == last.at.episode }
        return if ((handed ?: last.day) isLongAfter last.day && !isThere) place(last.at) else null
    }

    /** So long that nobody waits any more. */
    private infix fun PanelDay.isLongAfter(day: PanelDay) = number - day.number >= PanelReport.SILENT_DAYS

    /** Whoever stops where something broke was not lost by the story, unless he says so himself. */
    private fun Set<PanelFact>.isOurFault() = any { it is PanelFact.Broke } && PanelFact.Loss.SAID_SO !in this

    private fun Set<PanelFact>.isTriedInVain() = any { it is PanelFact.Missed } && none { it is PanelFact.Solved }
}

private fun PanelRecord.facts(): List<PanelFact> =
    when (this) {
        is PanelRecord.Stop -> {
            listOf(PanelFact.Loss.ANY, if (away == Away.DAY) PanelFact.Loss.DAY else PanelFact.Loss.LONGER)
        }

        is PanelRecord.Lost -> {
            listOfNotNull(PanelFact.Loss.ANY, PanelFact.Loss.SAID_SO, why?.let(PanelFact::Because))
        }

        is PanelRecord.Miss -> {
            listOf(PanelFact.Missed(how, option))
        }

        is PanelRecord.Solved -> {
            listOf(PanelFact.Solved(hint))
        }

        is PanelRecord.Broken -> {
            listOf(PanelFact.Broke(how))
        }

        is PanelRecord.Left, is PanelRecord.Answer, is PanelRecord.Finished -> {
            emptyList()
        }
    }
