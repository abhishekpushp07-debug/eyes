package studio.sim

import studio.kernel.Rng

internal class FirstRight<I : Any> : Policy<I> {
    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> =
        moves.firstOrNull { it.kind == MoveKind.CLAIM }
            ?: moves.firstOrNull { it.right == true }
            ?: moves.firstOrNull { it.right == null }
            ?: moves.first()
}

internal class WrongFirst<I : Any> : Policy<I> {
    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> =
        moves.firstOrNull { it.right == false && it.input !in history } ?: FirstRight<I>().choose(moves, history, rng)
}

internal class Random<I : Any> : Policy<I> {
    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> = moves[rng.nextInt(moves.size).first]
}

internal class Cautious<I : Any> : Policy<I> {
    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> {
        val (draw, next) = rng.nextInt(QUARTERS)
        val dismiss = moves.firstOrNull { it.kind == MoveKind.DISMISS }
        val decline = moves.firstOrNull { it.kind == MoveKind.DECLINE }
        if (dismiss != null && draw < QUARTERS / TWO) return dismiss
        if (decline != null && draw == QUARTERS - ONE) return decline
        val offer = moves.firstOrNull { it.kind == MoveKind.CLAIM }
        if (offer != null && draw != QUARTERS - ONE) return offer
        val other = moves.filterNot { it == dismiss || it == decline || it == offer }
        val choices = other.ifEmpty { moves }
        return choices[next.nextInt(choices.size).first]
    }

    private companion object {
        const val QUARTERS = 4
    }
}

internal class Scripted<I : Any>(
    inputs: List<I>,
) : Policy<I> {
    private val script = inputs.toList()

    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> {
        val input = script.getOrNull(history.size)
        return requireNotNull(moves.firstOrNull { it.input == input }) { "Scenario diverged at input ${history.size}" }
    }
}

/** Prefer the least visited option. Use the immutable campaign snapshot for the whole scheduling batch. */
internal class Weighted<I : Any>(
    counts: Map<OptionKey, Int>,
) : Policy<I> {
    private val visits = counts.toMap()

    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> {
        val options = moves.filter { it.key != null }
        val minimum = options.minOfOrNull { visits[it.key] ?: ZERO }
        val candidates = if (minimum == null) moves else options.filter { (visits[it.key] ?: ZERO) == minimum }
        return candidates[rng.nextInt(candidates.size).first]
    }
}

private const val ONE = 1
private const val TWO = 2
private const val ZERO = 0

/** Stable CLI and development launch values. Never use enum ordinals in a saved run. */
internal enum class PolicyId(
    val id: String,
) {
    FIRST_RIGHT("first-right"),
    WRONG_FIRST("wrong-first"),
    RANDOM("random"),
    CAUTIOUS("cautious"),
    SCRIPTED("scripted"),
    WEIGHTED("weighted"),
    ;

    fun <I : Any> create(
        script: List<I> = emptyList(),
        visits: Map<OptionKey, Int> = emptyMap(),
    ): Policy<I> =
        when (this) {
            FIRST_RIGHT -> FirstRight()
            WRONG_FIRST -> WrongFirst()
            RANDOM -> Random()
            CAUTIOUS -> Cautious()
            SCRIPTED -> Scripted(script)
            WEIGHTED -> Weighted(visits)
        }

    companion object {
        fun parse(id: String): PolicyId? = entries.firstOrNull { it.id == id }
    }
}
