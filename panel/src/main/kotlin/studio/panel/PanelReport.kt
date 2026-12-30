package studio.panel

import studio.script.model.seal.BuildMark

/** What can be said of a player at one line, or in one episode. A player says each thing once, however often he did it. */
public sealed interface PanelFact {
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

    public data class Because(
        val why: LostWhy,
    ) : PanelFact

    public data class Missed(
        val how: MissKind,
        val option: Int? = null,
    ) : PanelFact

    /** With the number of the hint that rescued him, or zero. */
    public data class Solved(
        val hint: Int,
    ) : PanelFact

    /** The app, an update or the save gave way under him here. That is ours, and never something he got wrong. */
    public data class Broke(
        val how: BrokenHow,
    ) : PanelFact

    /** He tried, and no right answer of his is known: used up, left alone, not told, or he is still at it. */
    public data object Unsolved : PanelFact

    public data object Finished : PanelFact

    /** One of the three questions after an episode. Without an [answer] he passed it by. */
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
    /** Counted over the players who opened the episode. */
    public val episodes: Map<PanelEpisode, GroupCounts<PanelFact>?>,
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
            val counted = people.filter { it.yes.counts != null }
            val facts = counted.associateWith { it.facts() }
            val lines = facts.values.flatMap { it.keys }.toSortedSet(storyOrder)
            val opened = counted.flatMap { player -> player.records.map { it.at.whole } }.distinct()
            return PanelReport(
                lines.associateWith { at ->
                    over(facts.filterKeys { it.reached(at) }.mapValues { it.value[at].orEmpty() })
                },
                opened.sortedWith(compareBy({ it.season }, { it.episode })).associateWith { episode ->
                    over(counted.mapNotNull { player -> player.said(episode)?.let { player to it } }.toMap())
                },
                counted.filter { it.yes.road != null }.map { PanelRoad(it.mark, it.records) },
                people.flatMap { it.words },
                counted.map { it.handed },
            )
        }
    }
}

/**
 * An open road stands beside the counts, and whoever takes the open ones away from a count sees what is left. If those
 * are one to four players, they are not in the count: they said yes to a group and not to their road.
 */
private fun over(players: Map<Player, Set<PanelFact>>): GroupCounts<PanelFact>? {
    val open = players.filterKeys { it.yes.road != null }
    return GroupCounts.over((if (players.size - open.size < GroupCounts.SMALLEST) open else players).values)
}

private val PanelLine.whole: PanelEpisode get() = PanelEpisode(season, episode)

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
    private val finished = records.filterIsInstance<PanelRecord.Finished>().map { place(it.at) }

    /** All his files as one. His words are not in it, because they are never counted. */
    fun asOne(): PanelFile = PanelFile(mark, yes, records, paper = PanelPaper(handed))

    /** The story runs forward, so whoever was at a later line of the same edition has come past this one. */
    fun reached(at: PanelLine): Boolean =
        records.map { place(it.at) }.any { it.copy(line = at.line) == at && (it.line >= at.line || it in finished) }

    fun facts(): Map<PanelLine, Set<PanelFact>> {
        val facts = records.groupBy({ place(it.at) }, { it.facts() }).mapValues { it.value.flatten().toMutableSet() }
        silentAt()?.let { facts.getValue(it).addAll(listOf(PanelFact.Loss.SILENT, PanelFact.Loss.ANY)) }
        for (all in facts.values) {
            if (all.isTriedInVain()) all.add(PanelFact.Unsolved)
            if (all.isOurFault()) all.removeAll { it is PanelFact.Loss }
        }
        return facts.filterValues { it.isNotEmpty() }
    }

    fun said(episode: PanelEpisode): Set<PanelFact>? {
        val here = records.filter { it.at.whole == episode }.ifEmpty { return null }
        val answers = here.filterIsInstance<PanelRecord.Answer>().map { PanelFact.Said(it.question, it.answer) }
        return answers.toSet() + setOf(PanelFact.Finished).filter { here.any { it is PanelRecord.Finished } }
    }

    /** Only what he hands in later can say that he went no further. An old file knows nothing of the days after it. */
    private fun silentAt(): PanelLine? {
        val last = records.lastOrNull() ?: return null
        val silent = (handed ?: last.day).number - last.day.number >= PanelReport.SILENT_DAYS
        return place(last.at).takeIf { at -> silent && finished.none { it.whole == at.whole } }
    }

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
