package studio.ui.kit.components

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Times in milliseconds and places in pixels.
internal class CreditRollTest {
    private val season = 40 * LINE

    private fun roll(
        lines: Float = season,
        stopped: Boolean = false,
    ) = CreditRoll(lines, WINDOW, 1f, stopped = stopped)

    private fun CreditRoll.end(from: Long = 0L) = (from..LONG).first(::ends)

    @Test
    fun `a season runs a little more than a minute and every line can be read`() {
        assertTrue(roll().end() in 65_000L..75_000L)
        for (window in listOf(WINDOW, 60f)) {
            val roll = CreditRoll(season, window, 1f)
            val foot = (0..LONG).first { roll.placeAt(it) >= season / 2 }
            assertTrue((foot..LONG).first { roll.placeAt(it) >= season / 2 + window } - foot >= 5_000L)
        }
    }

    @Test
    fun `larger letters run longer and not faster`() {
        val (normal, large) = roll() to roll(season * 1.5f)
        assertEquals(normal.placeAt(20_000L), large.placeAt(20_000L))
        assertTrue(large.end() > normal.end() * 5 / 4)
    }

    @Test
    fun `a sharper screen has more pixels and takes as long`() {
        val sharp = CreditRoll(season * SHARP, WINDOW * SHARP, SHARP)
        assertTrue(abs(roll().placeAt(20_000L) * SHARP - sharp.placeAt(20_000L)) < 1f)
        assertTrue(abs(sharp.end() - roll().end()) < 20L)
    }

    @Test
    fun `it starts and ends softly and never jumps, whatever frames are dropped`() {
        val roll = roll()
        val end = roll().end()
        val steps = (0 until end).map { roll.placeAt(it + 1) - roll.placeAt(it) }
        assertTrue(steps.all { it in -NEAR..FASTEST }, "${steps.min()} ${steps.max()}")
        assertTrue(steps.take(100).average() < steps[10_000] / 8 && steps.takeLast(100).average() < steps[10_000] / 8)
        assertEquals(season + WINDOW, roll.placeAt(end))
        val dropped = Random(1)
        repeat(100) {
            val now = dropped.nextLong(end)
            assertEquals(roll().placeAt(now), roll.placeAt(now))
        }
    }

    @Test
    fun `his finger moves it both ways, and it goes on a second after he let go`() {
        val roll = roll()
        val at = roll.placeAt(20_000L)
        roll.take(20_000L)
        assertEquals(at, roll.placeAt(30_000L))
        roll.drag(50f)
        roll.drag(-250f)
        assertEquals(at - 200f, roll.placeAt(30_000L))
        roll.letGo(30_000L)
        assertEquals(at - 200f, roll.placeAt(31_000L))
        assertTrue(roll.placeAt(33_000L) > at - 200f)
        roll.take(33_000L)
        roll.drag(-LONG.toFloat())
        assertEquals(0f, roll.placeAt(33_000L))
    }

    @Test
    fun `thrown it runs out, stays inside and goes on from there`() {
        for (thrown in listOf(2f, -2f, 90f, -90f)) {
            val roll = roll()
            roll.take(20_000L)
            val at = roll.placeAt(20_000L)
            roll.letGo(20_000L, thrown)
            val places = (20_000L..21_000L).map(roll::placeAt)
            assertTrue(places.all { it in 0f..season + WINDOW } && (places.last() - at) * thrown > 0)
            assertTrue(abs(places.last() - places[900]) < 2f, "$thrown")
            assertTrue(roll.placeAt(25_000L) > places.last() || places.last() == season + WINDOW)
        }
    }

    @Test
    fun `a tap stops it until the next tap`() {
        val roll = roll()
        val at = roll.placeAt(20_000L)
        roll.tap(20_000L)
        assertTrue(roll.stopped)
        val stands = roll.placeAt(22_000L)
        assertTrue(stands - at in 0f..LINE / 2)
        assertTrue(roll.placeAt(20_016L) > at)
        roll.take(40_000L)
        roll.drag(LINE)
        roll.letGo(40_100L)
        assertTrue(abs(stands + LINE - roll.placeAt(LONG)) < NEAR, "a finger does not wake it")
        assertFalse(roll.ends(LONG))
        roll.tap(LONG)
        assertTrue(roll.placeAt(LONG + 5_000L) > stands + LINE && !roll.stopped)
    }

    @Test
    fun `whoever leaves and comes back goes on where he was`() {
        val roll = roll()
        roll.take(20_000L)
        roll.letGo(LONG)
        val at = roll.placeAt(LONG)
        assertEquals(roll().placeAt(20_000L), at)
        val (rolls, stands) = listOf(false, true).map { CreditRoll(season, WINDOW, 1f, roll.shareAt(LONG), it) }
        assertTrue(abs(rolls.placeAt(0L) - at) < NEAR)
        assertTrue(rolls.placeAt(5_000L) > at + LINE)
        assertEquals(stands.placeAt(0L), stands.placeAt(LONG))
    }

    @Test
    fun `the end comes exactly once`() {
        val natural = roll()
        assertEquals(1, (0..LONG).count(natural::ends))
        natural.skip(LONG)
        assertFalse(natural.ends(LONG))

        val skipped = roll()
        skipped.skip(0L)
        assertEquals(listOf(true, false), List(2) { skipped.ends(0L) })

        val stopped = roll()
        stopped.tap(10L)
        stopped.skip(20L)
        assertTrue(stopped.ends(20L), "whoever has stopped it may still leave")

        val held = roll()
        held.take(10L)
        held.drag(LONG.toFloat())
        assertFalse(held.ends(LONG))
        held.letGo(LONG)
        assertFalse(held.ends(LONG + 999L))
        assertTrue(held.ends(LONG + 1_000L))
        assertTrue(roll(lines = 0f).end() > 0L)
    }

    private companion object {
        const val LINE = 44f
        const val WINDOW = 640f
        const val SHARP = 2.75f
        const val LONG = 200_000L
        const val NEAR = 0.01f
        const val FASTEST = 0.036f
    }
}
