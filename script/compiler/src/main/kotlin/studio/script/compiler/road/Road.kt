package studio.script.compiler.road

import studio.kernel.FlagId

/** Something that is true of a player's road once it has happened, and stays true: nothing is ever taken back. */
public sealed interface Fact {
    /** An answer has set this flag. */
    public data class Holds(
        val flag: FlagId,
    ) : Fact

    /** This operation of this episode has been played. */
    public data class Passed(
        val episode: Int,
        val op: Int,
    ) : Fact
}

/**
 * One question on a road. [options] in the order in which they are taken; empty when he leaves it lying. [at] is the
 * operation where he does it: the question's own, or a later one for something he had set aside.
 */
public data class Pick(
    val episode: Int,
    val at: Int,
    val interaction: Int,
    val options: List<Int>,
)

/**
 * A question about all roads at once: can somebody stand here with [test] true? Here is the arrival at [op], or the end
 * of [episode]. [test] is given those of [facts] that have happened, and may ask about no others.
 */
public class Goal(
    public val episode: Int,
    public val op: Int? = null,
    public val facts: Set<Fact> = emptySet(),
    public val test: (Set<Fact>) -> Boolean = { true },
)

public sealed interface Finding {
    /** Somebody can. These answers matter; every question that is not named here may be answered in any way. */
    public data class Road(
        val picks: List<Pick>,
    ) : Finding

    /** Nobody can, whatever he answers. This is a proof, not a search that gave up. */
    public data object Nowhere : Finding

    /** The search was cut off at its limit, so nothing is known. */
    public data object Unknown : Finding
}
