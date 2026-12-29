package studio.ui.phone

import kotlin.test.*
import studio.engine.session.RecorderState
import studio.kernel.ThreadId
import studio.ui.phone.shell.RecordingBar
import studio.ui.phone.shell.RecordingBar.Surface
import studio.ui.phone.shell.RecordingBar.Visit

/** Input assertions for two pending shell captures. These are not rendered snapshots. */
class RecordingBarShotsTest {
    private val state = RecorderState.Live(ThreadId("sample"), "Room", 61_000, null)

    @Test fun conversation() {
        val visit = Visit(state, Surface.OTHER)
        val bar = RecordingBar({ visit }) { error("capture only") }
        val strip = assertNotNull(bar.indicator(visit, 60_000)?.strip)
        assertEquals("Room", strip.place)
        assertEquals(61_000L, strip.elapsedMs)
    }

    @Test fun lock() {
        val visit = Visit(state, Surface.LOCK)
        val bar = RecordingBar({ visit }) { error("capture only") }
        assertNull(assertNotNull(bar.indicator(visit)).strip)
    }
}
