package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.render.fx.watch.FrameTag
import studio.render.fx.watch.FrameWatch

internal class FrameWatchTest {
    @Test
    fun ringsStaySeparateWhileTheRollingWindowFollowsNavigation() {
        val watch = FrameWatch()
        val screen = FrameTag("a", null)
        val overlay = FrameTag("a", "b")
        assertNull(watch.summary(overlay))
        repeat(CAPACITY) { watch.record(screen, START, ON_TIME, ON_TIME) }
        watch.record(screen, NEXT, LATE, ON_TIME)
        watch.record(overlay, NEXT, ON_TIME, ON_TIME)
        val summary = requireNotNull(watch.summary(screen))
        assertEquals(CAPACITY, summary.count)
        assertEquals(ONE, summary.overOne)
        assertEquals(ONE, summary.overTwo)
        assertEquals(ONE, summary.overFour)
        assertEquals(ON_TIME, summary.times.p95Ns)
        assertEquals(LATE, summary.times.worstNs)
        assertEquals(ONE, watch.summary(overlay)?.count)
        assertEquals(HALF, watch.jankRatio(WINDOW), CLEAN)
        assertEquals(CLEAN, watch.jankRatio(WINDOW + NEXT), CLEAN)
    }

    @Test
    fun boundedStateStorageReusesOldRingsWithoutLosingRecentJank() {
        val watch = FrameWatch()
        val pinned = FrameTag("current", null)
        repeat(MANY_STATES) { index ->
            watch.record(FrameTag("other", index.toString()), START, LATE, ON_TIME)
            watch.record(pinned, START, ON_TIME, ON_TIME)
        }
        assertNull(watch.summary(FrameTag("other", START.toString())))
        val last = FrameTag("other", MANY_STATES.dec().toString())
        assertEquals(ONE, watch.summary(last)?.count)
        assertEquals(MANY_STATES, watch.summary(pinned)?.count)
        assertEquals(HALF, watch.jankRatio(START), CLEAN)
        assertEquals(CLEAN, watch.jankRatio(WINDOW), CLEAN)
    }

    private companion object {
        const val MANY_STATES = 96
        const val START = 0L
        const val NEXT = 1000L
        const val WINDOW = 3000L
        const val ON_TIME = 10L
        const val LATE = 41L
        const val CAPACITY = 600
        const val ONE = 1
        const val HALF = 0.5
        const val CLEAN = 0.0
    }
}
