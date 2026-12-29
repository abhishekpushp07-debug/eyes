package studio.script.model.story

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.frozenList
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

/** How a scene ended, best first. A scene is as good as its worst part, so parts are joined with [and]. */
@Serializable
public enum class Degree {
    @SerialName("clean")
    CLEAN,

    @SerialName("costly")
    COSTLY,

    @SerialName("lost")
    LOST,

    ;

    public infix fun and(other: Degree): Degree = maxOf(this, other)
}

/**
 * What the player decided, move by move: this unit at that post, that way at this corner, this paper at that moment.
 * It travels as an ordinary answer, so the journal keeps it and no new input is needed.
 */
@ConsistentCopyVisibility
public data class Order private constructor(
    val moves: List<Move>,
) {
    public constructor(moves: Collection<Move>) : this(moves.frozenList())

    public data class Move(
        val at: String,
        val what: String,
    )

    /** The last word counts when a post was given twice. */
    public operator fun get(at: String): String? = moves.lastOrNull { it.at == at }?.what

    public fun target(): Target.Sequence =
        Target.Sequence(moves.map { Target.Against(ClaimId(it.at), Target.Text(it.what)) })

    public companion object {
        /** Null when the answer is not an order at all. An empty order is an order: nobody was sent. */
        public fun of(target: Target): Order? {
            if (target !is Target.Sequence || target.openTail) return null
            return Order(target.items.map { move(it) ?: return null })
        }

        private fun move(item: Target): Move? {
            val what = (item as? Target.Against)?.target as? Target.Text ?: return null
            return Move(item.claim.value, what.folded)
        }
    }
}
