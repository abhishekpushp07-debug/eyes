package review.d1

import kotlin.test.*
import studio.apps.recorder.RecorderPlugin
import studio.apps.recorder.list.RecordingsList.Recording
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.kernel.ContactId
import studio.kernel.ThreadId

/** Only this standalone harness consumes the internal selector. */
class SelectorListTest {
    @Test fun stoppingATakeUsesTheAuthorizedWrittenLengthInsteadOfTheLastRevealedOffset() {
        val title = RecorderPlugin.Title("App", "icon", "Empty")
        val selector = RecorderSelector()
        val thread = ThreadId("take")
        var visit = RecorderPlugin.Visit(title, selector.recorder, emptyList())
        var opened: ThreadId? = null
        val plugin = assertNotNull(RecorderPlugin.forTitle(title, { visit }) { _, target -> opened = target })
        assertTrue(assertNotNull(plugin.home()).rows.isEmpty())
        val take = assertNotNull(selector.start(thread, "Room"))
        visit = RecorderPlugin.Visit(title, selector.recorder, emptyList(), "Day")
        val live = assertNotNull(plugin.home())
        assertEquals("00:00", live.rows.single().time())
        assertTrue(selector.reveal(take, 0, RecordingRow(5000, ContactId("a"), "blue", false)))
        visit = RecorderPlugin.Visit(title, selector.recorder, emptyList(), "Day")
        assertEquals("00:05", assertNotNull(plugin.home()).rows.single().time())
        assertTrue(selector.stop(take))
        val finished = Recording(thread, "Room", "Day", 0, 1_148_000)
        visit = RecorderPlugin.Visit(title, selector.recorder, listOf(finished))
        assertFalse(plugin.open(live, 0))
        val replay = assertNotNull(plugin.home())
        assertEquals("19:08", replay.rows.single().time())
        assertTrue(plugin.open(replay, 0))
        assertEquals(thread, opened)
    }
}
