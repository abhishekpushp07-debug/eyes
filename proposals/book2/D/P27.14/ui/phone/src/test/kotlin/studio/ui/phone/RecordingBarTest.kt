package studio.ui.phone

import kotlin.test.*
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.ThreadId
import studio.ui.phone.shell.RecordingBar
import studio.ui.phone.shell.RecordingBar.Surface
import studio.ui.phone.shell.RecordingBar.Visit

class RecordingBarTest {
    private val thread = ThreadId("take")
    private val selector = RecorderSelector()
    private val take = assertNotNull(selector.start(thread, "Room"))
    private var visit = Visit(selector.recorder, Surface.OTHER)
    private val opened = mutableListOf<ThreadId>()
    private val bar = RecordingBar({ visit }, opened::add)

    @Test fun groupTapOpensLiveOnceAcrossDraws() {
        val first = assertNotNull(bar.indicator(visit, 10)?.strip)
        val second = assertNotNull(bar.indicator(visit, 20)?.strip)
        assertEquals(20L, second.elapsedMs)
        assertTrue(first.tap())
        assertFalse(second.tap())
        assertEquals(listOf(thread), opened)
        visit = Visit(selector.recorder, Surface.RECORDER)
        assertNull(bar.indicator(visit))
    }

    @Test fun idleHasNoIndicatorAnywhereAndEndUsesOneExit() {
        val previous = visit
        val tap = assertNotNull(bar.indicator(visit)?.strip).tap
        assertTrue(selector.stop(take))
        for (surface in Surface.entries) {
            visit = Visit(selector.recorder, surface)
            assertNull(bar.indicator(visit))
            assertFalse(tap())
            assertEquals(surface == Surface.OTHER, bar.standardExit(previous, visit))
        }
        assertTrue(opened.isEmpty())
    }

    @Test fun lockThenSameThreadReplacementCannotReuseOldGestures() {
        val previous = visit
        val tap = assertNotNull(bar.indicator(visit)?.strip).tap
        visit = Visit(selector.recorder, Surface.LOCK)
        assertFalse(tap())
        assertNull(bar.indicator(previous))
        assertFalse(bar.standardExit(previous, visit))
        visit = Visit(RecorderState.Live(thread, "Room", 0, null), Surface.OTHER)
        assertFalse(tap())
        assertTrue(assertNotNull(bar.indicator(visit)?.strip).tap())
    }

    @Test fun failedRouteCannotBeRetriedByNestedOrRepeatedTap() {
        lateinit var tap: () -> Boolean
        val route = RecordingBar({ visit }) {
            assertFalse(tap())
            error("ambiguous navigation")
        }
        tap = assertNotNull(route.indicator(visit)?.strip).tap
        assertFailsWith<IllegalStateException> { tap() }
        assertFalse(tap())
    }
}
