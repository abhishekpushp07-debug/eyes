package studio.sim

internal data class Exploration<E : Any>(
    val states: Int,
    val endings: Map<E, Int>,
    val maximumDepth: Int,
    val failures: ExplorationFailures,
    val budgetExceeded: Boolean,
) {
    val stuck get() = failures.stuck
    val faults get() = failures.faults
}

internal data class ExplorationFailures(
    val stuck: Int,
    val faults: Int,
)

/** Explicit frames keep deep linear routes off the JVM stack and retain only the current route. */
internal class Exhaustive<W : Any, I : Any, H : Any, E : Any>(
    private val hash: (W) -> H,
    private val ending: (W) -> E?,
    private val moves: (W) -> List<I>,
    private val apply: (W, I) -> W?,
) {
    fun explore(
        start: W,
        budget: Int,
    ): Exploration<E> {
        require(budget > ZERO)
        val visited = hashSetOf<H>()
        val stack = ArrayDeque<Frame<W, I>>()
        val endings = mutableMapOf<E, Int>()
        var maxDepth = ZERO
        var stuck = ZERO
        var faults = ZERO
        var exceeded = false

        fun visit(world: W) {
            val key = hash(world)
            if (key in visited) return
            if (visited.size == budget) {
                exceeded = true
                return
            }
            visited.add(key)
            maxDepth = maxOf(maxDepth, stack.size)
            val end = ending(world)
            if (end != null) {
                endings.merge(end, ONE, Int::plus)
                return
            }
            val valid = moves(world)
            if (valid.isEmpty()) stuck++ else stack.addLast(Frame(world, valid.iterator()))
        }

        visit(start)

        while (!exceeded) {
            val top = stack.nextFrame() ?: break
            val next = apply(top.world, top.remaining.next())
            if (next != null) visit(next) else faults++
        }
        return Exploration(visited.size, endings.toMap(), maxDepth, ExplorationFailures(stuck, faults), exceeded)
    }

    private fun ArrayDeque<Frame<W, I>>.nextFrame(): Frame<W, I>? {
        while (isNotEmpty()) {
            val frame = last()
            if (frame.remaining.hasNext()) return frame
            removeLast()
        }
        return null
    }

    private class Frame<W, I>(
        val world: W,
        val remaining: Iterator<I>,
    )
}

private const val ONE = 1
private const val ZERO = 0
