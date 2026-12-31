package studio.panel

/**
 * Counts over players, and the only way a number about players leaves this module.
 *
 * Every number stands over a group of at least [SMALLEST] players; under that there is no object, so nobody can print
 * one by mistake. A count itself may be one: "one of nine stopped here" does not say who. A player is counted once for
 * an answer, however often he gave it.
 */
public class GroupCounts<K : Any> private constructor(
    /** How many players stand under these counts. */
    public val players: Int,
    private val counts: Map<K, Int>,
) {
    /** What was answered at all, the most frequent first. */
    public val answers: List<K> get() = counts.keys.toList()

    public fun of(answer: K): Int = counts[answer] ?: NOBODY

    override fun toString(): String = "$players: $counts"

    public companion object {
        public const val SMALLEST: Int = 5
        private const val NOBODY = 0

        /** One set of answers for each player who was asked, an empty one included. */
        public fun <K : Any> over(players: Collection<Set<K>>): GroupCounts<K>? =
            over(players.size, players.flatten().groupingBy { it }.eachCount())

        /** [counts] that were made before, over so many [players], each of whom is in every one of them at most once. */
        internal fun <K : Any> over(
            players: Int,
            counts: Map<K, Int>,
        ): GroupCounts<K>? {
            if (players < SMALLEST) return null
            return GroupCounts(players, counts.entries.sortedByDescending { it.value }.associate { it.toPair() })
        }

        /**
         * The same question for parts of the panel, for example by language. If one part is too small nothing is split:
         * the whole minus the large parts would give that part away.
         */
        public fun <G : Any, K : Any> split(parts: Map<G, Collection<Set<K>>>): Map<G, GroupCounts<K>>? =
            parts.mapValues { (_, players) -> over(players) ?: return null }.takeIf { it.isNotEmpty() }
    }
}
