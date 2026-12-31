package studio.panel

import kotlinx.serialization.Serializable

/**
 * What many players did in one edition of an episode, added up and without a mark. It holds small numbers too, so it
 * never leaves the owner's folder: only [GroupCounts] lets a number out.
 */
@Serializable
internal data class Evenings(
    /** How many went no further than this line. Whoever finished has every line behind him. */
    private val far: Map<Int, Int> = emptyMap(),
    private val lines: Map<Int, Map<PanelFact, Int>> = emptyMap(),
    /** That they finished, and what they said afterwards. */
    private val end: Map<PanelFact, Int> = emptyMap(),
) {
    val troubled: Set<Int> get() = lines.keys

    /** Only for players who stand under neither of the two yet. */
    operator fun plus(other: Evenings): Evenings =
        Evenings(far.add(other.far), lines.with(other.lines) { one, two -> one.add(two) }, end.add(other.end))

    /** The story runs forward, so whoever was at a later line has come past [line]. */
    fun at(line: Int): Counted = Counted(far.filterKeys { it >= line }.values.sum(), lines[line].orEmpty())

    fun whole(): Counted = Counted(far.values.sum(), end)

    /**
     * The same without what all of them said alike of themselves, and what waits now: "5 of 5 would not go on tonight" is
     * said of each of the five. It is told together with the next ones, when [waiting] and they are of more than one mind,
     * or when ten are of the same.
     */
    fun told(waiting: Map<AfterQuestion, Answers> = emptyMap()): Pair<Evenings, Map<AfterQuestion, Answers>> {
        val (said, rest) = end.entries.partition { it.key is PanelFact.Said }
        val finished = end[PanelFact.Finished] ?: NOBODY
        val new =
            said.groupBy { (it.key as PanelFact.Said).question }.mapValues { (_, all) ->
                all.associate { it.toPair() }
            }
        val both =
            (waiting.keys + new.keys).associateWith { question ->
                val his = Answers(finished, new[question].orEmpty())
                val old = waiting[question] ?: Answers()
                his to Answers(old.asked + finished, old.given.add(his.given))
            }
        val (wait, tell) = both.entries.partition { (_, two) -> two.first.isOfOneMind && !two.second.isAllowed }
        val end =
            rest.associate { it.toPair() } +
                tell.flatMap {
                    it.value.second.given
                        .toList()
                }
        return Evenings(far, lines, end) to wait.associate { it.key to it.value.second }
    }

    companion object {
        fun of(
            players: List<Player>,
            episode: PanelLine,
            isSilenceTold: Boolean = true,
        ): Evenings =
            players.filter { episode in it.episodes }.fold(Evenings()) { all, his ->
                val facts = his.facts(isSilenceTold).filterKeys { it.whole == episode }
                all +
                    Evenings(
                        mapOf(his.farthest(episode) to ONE),
                        facts.entries.associate { (at, here) -> at.line to here.associateWith { ONE } },
                        his.said(episode).associateWith { ONE },
                    )
            }

        /**
         * An open road stands beside the counts, and whoever takes the open ones away from a count sees what is left. If
         * those are one to four players, they are not in the count: they said yes to a group and not to their road.
         */
        fun over(
            shut: Counted,
            open: Counted,
        ): GroupCounts<PanelFact>? {
            if (shut.players < GroupCounts.SMALLEST) return GroupCounts.over(open.players, open.facts)
            return GroupCounts.over(shut.players + open.players, shut.facts.add(open.facts))
        }

        private fun <K> Map<K, Int>.add(other: Map<K, Int>) = with(other, Int::plus)

        private fun <K, V : Any> Map<K, V>.with(
            other: Map<K, V>,
            add: (V, V) -> V,
        ): Map<K, V> = this + other.mapValues { (key, new) -> get(key)?.let { add(it, new) } ?: new }
    }
}

/** What a group that has finished said to one question about itself. */
@Serializable
internal data class Answers(
    val asked: Int = 0,
    val given: Map<PanelFact, Int> = emptyMap(),
) {
    val isOfOneMind: Boolean get() = asked in given.values
    val isAllowed: Boolean get() = isOfOneMind && asked >= ALIKE
}

internal class Counted(
    val players: Int,
    val facts: Map<PanelFact, Int>,
)

private const val NOBODY = 0
private const val ONE = 1
private const val ALIKE = 10
