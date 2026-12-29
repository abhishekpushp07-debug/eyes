package studio.ui.phone.paper

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** One cut: what it shows, and whether it comes from the second of the two pages. */
@Immutable
public data class Cut<T : Any>(
    public val id: T,
    public val second: Boolean,
)

/**
 * The same thing cut out of two pages, pair by pair, the latest pair first. One cut may lie open and wait for its partner.
 * Nothing lies on the strip twice, and the strip never knows whether two cuts look alike.
 */
@Immutable
public class PairStrip<T : Any> private constructor(
    public val pairs: ImmutableList<T>,
    public val open: Cut<T>?,
) {
    public constructor() : this(persistentListOf(), null)

    /**
     * The same strip comes back when the cut finds no place on it: the pair is complete, or something else from the other page
     * is waiting. Another cut from the page of the open one takes its place.
     */
    public fun tap(
        id: T,
        second: Boolean,
    ): PairStrip<T> {
        val cut = Cut(id, second)
        val waiting = open
        return when {
            id in pairs || cut == waiting -> this
            waiting == null || waiting.second == second -> PairStrip(pairs, cut)
            waiting.id == id -> PairStrip((listOf(id) + pairs).toImmutableList(), null)
            else -> this
        }
    }

    /** Takes the pair off, or the open cut. */
    public fun without(id: T): PairStrip<T> =
        PairStrip(pairs.filterNot { it == id }.toImmutableList(), open?.takeIf { it.id != id })

    public fun holds(cut: Cut<T>): Boolean = cut.id in pairs || cut == open
}
