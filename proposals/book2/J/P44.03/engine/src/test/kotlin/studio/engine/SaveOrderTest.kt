package studio.engine

import org.junit.Test
import studio.engine.save.History
import studio.engine.save.Lineage
import studio.engine.save.Order
import studio.engine.save.SaveOrder.compare
import studio.kernel.TitleId

class SaveOrderTest {
    private fun history(
        active: List<Int>? = null,
        past: List<List<Int>?> = emptyList(),
        finished: List<Int> = List(past.size) { 1 },
        origin: String = "first",
        writer: String = "one",
        title: String = "sample",
        keys: List<String> = List(finished.size + (if (active == null) 0 else 1)) { "episode-$it" },
    ) = History(TitleId(title), Lineage(origin, writer), keys, finished, past, active)

    @Test fun completeRouteIncludesBothSidesOfEveryBoundary() {
        val path = buildList {
            var past = emptyList<List<Int>>()
            for (day in 1..6) {
                val inputs = listOf(day, 0)
                for (length in 0..2) add(history(inputs.take(length), past))
                past = past + listOf(inputs)
                add(history(null, past))
            }
        }
        for (i in path.indices) for (j in path.indices) {
            val expected = when {
                i < j -> Order.Ancestor
                i > j -> Order.Descendant
                else -> Order.Same
            }
            check(compare(path[i], path[j]) == expected)
        }
    }

    @Test fun identicalCompactResultsCannotHideDifferentInputsOrBoundaries() {
        val left = history(past = listOf(listOf(1, 2), listOf(3)))
        val others = listOf(
            history(listOf(1, 0)), history(listOf(1, 2, 3)),
            history(past = listOf(listOf(1), listOf(2, 3))),
            history(past = listOf(listOf(1, 2), listOf(4))),
            history(past = listOf(listOf(1, 2)), finished = listOf(0)),
        )
        for (other in others) {
            check(compare(left, other) == Order.Diverged && compare(other, left) == Order.Diverged)
        }
    }

    @Test fun writerChangePreservesKinshipAndResetBreaksIt() {
        val first = history(listOf(9))
        check(compare(first, history(listOf(9), writer = "two")) == Order.Same)
        check(compare(first, history(listOf(9), origin = "reset")) == Order.Diverged)
    }

    @Test fun unavailableEvidenceOrForeignStructureDefersBothDirections() {
        val first = history(listOf(1))
        for (other in listOf(
            history(), history(listOf(1), title = "other"), history(past = listOf(null)),
            history(listOf(2), finished = listOf(1)), history(finished = emptyList(), past = listOf(emptyList())),
            history(listOf(1), keys = listOf("other")), history(past = listOf(listOf(1)), keys = listOf("other")),
        )) {
            check(compare(first, other) == null && compare(other, first) == null)
        }
    }
}
