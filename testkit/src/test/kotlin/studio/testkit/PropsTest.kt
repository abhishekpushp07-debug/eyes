package studio.testkit

import studio.kernel.Rng
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PropsTest {
    @Test
    fun failureReportsTheSameCaseAndItsDirectReplaySeed() {
        val states = mutableListOf<Long>()
        Props.forAll(SEED, RUNS) { states.add(it.state) }
        assertEquals(RUNS, states.toSet().size)
        val caseSeed = states[FAIL_INDEX]
        val cause = AssertionError("counterexample")
        val property: (Rng) -> Unit = { if (it.state == caseSeed) throw cause }
        val first = assertFailsWith<AssertionError> { Props.forAll(SEED, RUNS, property) }
        val second = assertFailsWith<AssertionError> { Props.forAll(SEED, RUNS, property) }
        assertEquals(first.message, second.message)
        val message = first.message.orEmpty()
        assertContains(message, "run $FAIL_INDEX")
        assertContains(message, "seed $SEED")
        assertContains(message, "Rng(${caseSeed}L)")
        assertContains(message, "counterexample")
        assertSame(cause, first.cause)
        assertSame(cause, assertFailsWith<AssertionError> { property(Rng(caseSeed)) })
    }

    @Test
    fun defaultRunsAreDistinctAndExceptionsKeepTheirCause() {
        val states = mutableSetOf<Long>()
        Props.forAll { states.add(it.state) }
        assertEquals(DEFAULT_RUNS, states.size)
        val cause = IllegalStateException("broken invariant")
        val failure = assertFailsWith<AssertionError> { Props.forAll { throw cause } }
        assertSame(cause, failure.cause)
        val interruption = InterruptedException()
        assertSame(interruption, assertFailsWith<InterruptedException> { Props.forAll { throw interruption } })
    }

    @Test
    fun medianUsesMiddleSamplesAfterSorting() {
        assertEquals(MIDDLE, Bench.medianInPlace(doubleArrayOf(HIGH, LOW, MIDDLE)))
        assertEquals(MIDDLE, Bench.medianInPlace(doubleArrayOf(HIGH, LOW)))
    }

    @Test
    fun warmupAndMeasuredRunsEachInvokeTheBlockOnce() {
        var calls = ZERO
        val measured = Bench.medianMs(WARMUP, RUNS) { calls++ }
        assertEquals(WARMUP + RUNS, calls)
        assertTrue(measured >= ZERO)
    }

    @Test
    fun sleepExceedsBudgetAndReportsMeasuredMilliseconds() {
        val failure =
            assertFailsWith<AssertionError> {
                Bench.assertUnder("deliberate sleep", BUDGET_MS, warmup = ZERO, runs = SLEEP_RUNS) {
                    Thread.sleep(SLEEP_MS)
                }
            }
        val message = failure.message.orEmpty()
        assertContains(message, "deliberate sleep")
        assertContains(message, "budget $BUDGET_MS ms")
        val measured = message.substringAfter("median ").substringBefore(" ms").toDouble()
        assertTrue(measured >= BUDGET_MS)
    }

    @Test
    fun theOwnClockSeesWorkAndNotTheTimeInWhichOthersHadTheComputer() {
        val asleep = Bench.median(ZERO, SLEEP_RUNS, Bench::ownNanos) { Thread.sleep(SLEEP_MS) }
        assertTrue(asleep < BUDGET_MS, "$asleep ms")
        val busy =
            Bench.median(ZERO, SLEEP_RUNS, Bench::ownNanos) {
                val end = Bench.ownNanos() + WORK_NANOS
                while (Bench.ownNanos() < end) Thread.onSpinWait()
            }
        assertTrue(busy >= BUDGET_MS, "$busy ms")
    }

    @Test
    fun invalidCountsAndBudgetsDoNotRunTheBody() {
        assertFailsWith<IllegalArgumentException> { Props.forAll(runs = ZERO) { error("unexpected run") } }
        assertFailsWith<IllegalArgumentException> { Bench.medianMs(runs = ZERO) { error("unexpected run") } }
        assertFailsWith<IllegalArgumentException> { Bench.medianMs(warmup = NEGATIVE) { error("unexpected run") } }
        assertFailsWith<IllegalArgumentException> {
            Bench.assertUnder("invalid", Double.NaN) { error("unexpected run") }
        }
    }

    private companion object {
        const val SEED = 41L
        const val DEFAULT_RUNS = 200
        const val RUNS = 8
        const val FAIL_INDEX = 3
        const val ZERO = 0
        const val NEGATIVE = -1
        const val LOW = 1.25
        const val MIDDLE = 2.25
        const val HIGH = 3.25
        const val WARMUP = 2
        const val SLEEP_MS = 30L
        const val BUDGET_MS = 5
        const val WORK_NANOS = 5_000_000L
        const val SLEEP_RUNS = 3
    }
}
