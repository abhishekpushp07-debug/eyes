package studio.script.compiler.incremental

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal enum class Tool(val limitMs: Long) {
    CLEAN(3_000),
    INCREMENTAL(300),
    ROUTE(2_000),
    REACH(1_000),
    CHECK(60_000),
    STORYBOARD(120_000),
}

internal enum class Budget(val factor: Int) { BUILDER(1), CI(3) }

internal fun timeTools(
    nanoTime: () -> Long = System::nanoTime,
    prepare: (Tool) -> Unit = {},
    run: (Tool) -> Unit,
): Map<Tool, Long> = Tool.entries.associateWith { tool ->
    prepare(tool)
    val start = nanoTime()
    run(tool)
    (nanoTime() - start).also { require(it > 0) }
}

internal fun enforce(budget: Budget, elapsedNs: Map<Tool, Long>) {
    for (tool in Tool.entries) {
        val ns = requireNotNull(elapsedNs[tool])
        val limit = tool.limitMs * budget.factor * 1_000_000
        require(ns in 1 until limit) { "$tool took $ns ns, expected under $limit ns for $budget" }
    }
}

class ToolTimingTest {
    @Test fun eachBudgetIsStrictAtNanosecondResolution() {
        val limits = listOf(3_000L, 300L, 2_000L, 1_000L, 60_000L, 120_000L)
        assertEquals(limits, Tool.entries.map { it.limitMs })
        for (budget in Budget.entries) {
            val good = Tool.entries.associateWith { it.limitMs * budget.factor * 1_000_000 - 1 }
            enforce(budget, good)
            for ((tool, ns) in good) {
                for (invalid in listOf(-1L, 0L, ns + 1, ns + 2)) {
                    assertFailsWith<IllegalArgumentException> { enforce(budget, good + (tool to invalid)) }
                }
                assertFailsWith<IllegalArgumentException> { enforce(budget, good - tool) }
            }
        }
    }

    @Test fun deliberatelySlowIncrementalFixtureFailsEvenWhenCiWouldPass() {
        var clock = 0L
        val observed = timeTools(nanoTime = { clock }) { tool ->
            clock += if (tool == Tool.INCREMENTAL) 301_000_000L else 1L
        }
        assertEquals(301_000_000L, observed[Tool.INCREMENTAL])
        assertEquals(6, observed.size)
        enforce(Budget.CI, observed)
        val failure = assertFailsWith<IllegalArgumentException> { enforce(Budget.BUILDER, observed) }
        assertEquals("INCREMENTAL took 301000000 ns, expected under 300000000 ns for BUILDER", failure.message)
    }

    @Test fun failedOperationOrInvalidClockCannotProduceARecord() {
        assertFailsWith<IllegalStateException> { timeTools { error("missing operation") } }
        assertFailsWith<IllegalArgumentException> { timeTools(nanoTime = { 42L }) {} }
        var clock = 10L
        assertFailsWith<IllegalArgumentException> { timeTools(nanoTime = { clock-- }) {} }
    }
}
