package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.platform.device.DeviceTier
import studio.platform.device.DeviceTier.Floor
import studio.platform.device.DeviceTier.Lite
import studio.platform.device.DeviceTier.Mid
import studio.platform.device.DeviceTier.Reference
import studio.platform.device.ThermalSignal.Level
import studio.platform.memory.PressureLevel
import studio.render.fx.governor.Allowance
import studio.render.fx.governor.GovernorV2
import studio.render.fx.governor.GovernorV2.Change
import studio.render.fx.governor.GovernorV2.Costs
import kotlin.math.abs

internal class GovernorV2Test {
    private data class Sample(
        val time: Long,
        val ratio: Double = 0.0,
        val heat: Level? = Level.NORMAL,
        val memory: PressureLevel? = null,
        val saver: Boolean = false,
        val held: Boolean = false,
        val touch: Boolean = false,
    )

    private fun normal(t: Long) = Sample(t)
    private fun slow(t: Long) = Sample(t, ratio = 0.081)
    private fun hot(t: Long) = Sample(t, heat = Level.THROTTLED)
    private fun warm(t: Long) = Sample(t, heat = Level.LIGHT)
    private fun low(t: Long) = Sample(t, memory = PressureLevel.LOW)
    private fun saver(t: Long) = Sample(t, saver = true)
    private fun tap(t: Long) = Sample(t, touch = true)

    @Test fun fortySequences() {
        var count = 0
        // Each expected string includes startup, then one digit for every sample.
        fun trace(tier: DeviceTier, expected: String, vararg samples: Sample, startSaving: Boolean = false) {
            count++
            val g = GovernorV2(tier, startSaving)
            val actual = StringBuilder().append(g.allowance.level)
            var held = false
            var touched = -500L
            for (s in samples) {
                if (s.touch || held || s.held) touched = s.time
                held = s.held
                val before = g.allowance.level
                val changed = g.update(s.time, s.ratio, s.heat, s.memory, s.saver, held, s.touch)
                val after = g.allowance.level
                assertEquals(before != after, changed)
                assertTrue(abs(before - after) <= 1)
                if (held || s.time - 500 < touched) assertEquals(before, after)
                if (tier == Lite) assertEquals(0, after)
                actual.append(after)
            }
            assertEquals("trace $count", expected, actual.toString())
        }

        // 1–8. Probed and saver starts
        trace(Lite, "000", normal(0), hot(1))
        trace(Floor, "11", normal(0))
        trace(Mid, "33", normal(0))
        trace(Reference, "44", normal(0))
        trace(Lite, "000", saver(0), normal(60000), startSaving = true)
        trace(Floor, "00", saver(0), startSaving = true)
        trace(Mid, "11", saver(0), startSaving = true)
        trace(Reference, "33", saver(0), startSaving = true)

        // 9–16. Frame and heat thresholds
        trace(Reference, "4444", Sample(0, 0.08), Sample(3000, 0.08), normal(60000))
        trace(Reference, "4443", slow(0), slow(2999), slow(3000))
        trace(Mid, "33333", slow(0), normal(2999), slow(3000), slow(5999))
        trace(Mid, "33221", slow(0), slow(3000), slow(5999), slow(6000))
        trace(Reference, "4332", hot(0), hot(2999), hot(3000))
        trace(Reference, "444", warm(0), warm(30000))
        trace(Floor, "100", hot(0), hot(30000))
        trace(Mid, "332", slow(0).copy(heat = null), slow(3000).copy(heat = null))

        // 17–24. Pressure, concurrent signals and ceiling changes
        trace(Reference, "43", Sample(0, memory = PressureLevel.MODERATE))
        trace(Reference, "4332", low(0), low(2999), low(3000))
        trace(Mid, "32", Sample(0, memory = PressureLevel.CRITICAL))
        trace(Mid, "322", hot(0).copy(memory = PressureLevel.LOW), low(0))
        trace(Mid, "3211", saver(0), saver(500), saver(60000))
        trace(Reference, "4333", saver(0), saver(500), saver(30500))
        trace(Floor, "1000", saver(0), saver(30000), low(60000).copy(saver = true))
        trace(Lite, "00000", slow(0), slow(3000), low(3001), normal(90000))

        // 25–32. Gestures, taps, lift, renewal and queued changes
        trace(Reference, "44443", hot(0).copy(held = true), normal(6000), normal(6499), normal(6500))
        trace(Mid, "33332", low(0).copy(held = true), low(5000).copy(held = true), normal(5500), normal(6000))
        trace(Floor, "1110", hot(0).copy(touch = true), normal(499), normal(500))
        trace(Mid, "33332", low(0).copy(touch = true), tap(450), normal(949), normal(950))
        trace(Mid, "33321", saver(0).copy(touch = true), saver(499), saver(500), saver(1000))
        trace(Reference, "44443", slow(0), slow(3000).copy(touch = true), normal(3499), normal(3500))
        trace(Reference, "43334", hot(0), normal(1), tap(30001), normal(30501))
        trace(Lite, "0000", low(0).copy(held = true), hot(1000), normal(90000))

        // 33–40. Clean time, interruptions and recovery caps
        trace(Reference, "43334", hot(0), normal(1), normal(30000), normal(30001))
        trace(Mid, "3222223", low(0), normal(1), warm(30000), normal(31000), normal(60999), normal(61000))
        trace(Mid, "3222223", hot(0), normal(1), slow(30000), normal(31000), normal(60999), normal(61000))
        trace(Floor, "100001", hot(0), normal(1), low(30000), normal(31000), normal(61000))
        trace(Reference, "4322234", hot(0), hot(3000), normal(4000), normal(33999), normal(34000), normal(64000))
        trace(Mid, "321123", saver(0), saver(500), normal(600), normal(30600), normal(60600))
        trace(Mid, "32233", hot(0), normal(1), normal(120000), normal(240000))
        trace(Floor, "0001", normal(0), normal(29999), normal(30000), startSaving = true)
        assertEquals(40, count)
    }

    @Test fun costRowsPreserveBookOneOrderAndExposeLossToThermalGuard() {
        val rows = listOf(
            Costs(Allowance(4), 100, 60, 30, 100),
            Costs(Allowance(3), 85, 30, 15, 100),
            Costs(Allowance(2), 70, 15, 10, 75),
            Costs(Allowance(1), 60, 10, 5, 50),
            Costs(Allowance(0), 0, 0, 0, 50),
        )
        val g = GovernorV2(Reference)
        for ((loss, row) in rows.withIndex()) {
            assertEquals(row, g.costs)
            assertEquals(loss, g.stepsLost)
            with(g.allowance) {
                assertEquals(loss < 1, grain)
                assertEquals(loss < 2, depth)
                assertEquals(loss < 3, blur)
                assertEquals(loss < 4, shader)
                assertEquals(loss < 4, idle3d)
            }
            g.update(loss * 3000L, 0.0, Level.THROTTLED, null, false, false)
            assertEquals(Change.THERMAL, g.reason)
        }
    }

    @Test fun invalidObservationsLeaveThePreviousStateIntact() {
        val g = GovernorV2(Reference)
        g.update(100, 0.1, null, null, false, false)
        for (ratio in listOf(-0.01, Double.NaN, Double.POSITIVE_INFINITY, 1.01)) {
            assertThrows(IllegalArgumentException::class.java) {
                g.update(5000, ratio, null, null, true, true)
            }
        }
        assertThrows(IllegalArgumentException::class.java) { g.update(99, 0.0, null, null, true, true) }
        assertTrue(g.update(3100, 0.1, null, null, false, false))
        assertEquals(Change.JANK, g.reason)
    }
}
