package studio.testkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class EngineDriverTest {
    @Test fun checksEachTransitionAndReusesTheCompiledFixture() {
        var loads = ZERO
        val accepted = mutableListOf<Int?>()
        val driver =
            EngineDriver.forTitle(
                "countdown",
                { title, episode ->
                    assertEquals("countdown", title)
                    loads++
                    episode
                },
                Countdown,
            ) { _, input -> accepted.add(input) }
        assertFailsWith<IllegalStateException> { driver.step }
        driver.start(TWO)
        assertFalse(driver.block)
        assertEquals(ONE, driver.apply(ONE))
        driver.runPolicy { _, remaining -> ONE.takeIf { remaining > ZERO } }
        assertTrue(driver.block)
        assertEquals(ZERO, driver.world)
        assertEquals(listOf(null, ONE, ONE), accepted)
        assertEquals("0", driver.transcript())
        assertEquals("hidden", driver.transcript(redact = true))
        assertFailsWith<IllegalStateException> { driver.apply(ONE) }
        assertEquals(ZERO, driver.world)
        assertEquals(listOf(null, ONE, ONE), accepted)
        driver.start(TWO)
        assertEquals(ONE, loads)
        assertEquals(TWO, driver.world)
    }

    private object Countdown : EngineAdapter<Int, Int, Int, Boolean, Int> {
        override fun start(
            fixture: Int,
            previous: Int?,
        ) = fixture

        override fun apply(
            fixture: Int,
            world: Int,
            input: Int,
        ) = world - input

        override fun world(step: Int) = step

        override fun block(step: Int) = step == ZERO

        override fun check(
            fixture: Int,
            world: Int,
        ) = if (world in ZERO..fixture) emptyList() else listOf("out of range")

        override fun transcript(
            world: Int,
            redact: Boolean,
        ) = if (redact) "hidden" else world.toString()
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
    }
}
