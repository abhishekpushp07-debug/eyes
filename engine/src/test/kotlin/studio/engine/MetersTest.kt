package studio.engine

import studio.engine.world.MeterDelta
import studio.engine.world.World
import studio.engine.world.adjustMeter
import studio.engine.world.setFlag
import studio.kernel.FlagId
import studio.kernel.MeterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class MetersTest {
    @Test fun boundsAndUnknownMetersAreSilent() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        val def = title.manifest.meters.first()
        val meter = def.id
        val atZero = start.adjustMeter(meter, -def.start).world
        val down = atZero.adjustMeter(meter, -ONE)
        assertEquals(MeterDelta(meter, ZERO, -ONE), down.emit)
        assertEquals(-ONE, down.world.meters[meter])
        val maximum = atZero.adjustMeter(meter, def.max).world
        for (delta in listOf(ONE, Int.MAX_VALUE)) {
            val saturated = maximum.adjustMeter(meter, delta)
            assertNull(saturated.emit)
            assertSame(maximum, saturated.world)
        }
        assertEquals(
            def.min,
            down.world
                .adjustMeter(meter, Int.MIN_VALUE)
                .world.meters[meter],
        )
        val unknown = start.adjustMeter(MeterId("unknown"), ONE)
        assertNull(unknown.emit)
        assertSame(start, unknown.world)
    }

    @Test fun settingAFlagTwiceProducesOneFact() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        val flag = FlagId("VISITED")
        val once = start.setFlag(flag)
        val twice = once.world.setFlag(flag)
        assertTrue(start.flags.isEmpty())
        assertEquals(flag, once.emit)
        assertNull(twice.emit)
        assertSame(once.world, twice.world)
        assertEquals(flag, twice.world.flags.single())
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
    }
}
