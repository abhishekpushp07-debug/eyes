package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.RecorderPlugin.Title
import studio.apps.recorder.RecorderPlugin.Visit
import studio.apps.recorder.list.RecordingsList.Recording
import studio.engine.session.RecorderState.Idle
import studio.engine.session.RecorderState.Live
import studio.kernel.ThreadId

class RecorderPluginTest {
    private val title = Title("Name A", "icon-a", "Empty A")
    private val item = Recording(ThreadId("r1"), "Place A", "Date Z", 10, 1_148_000)
    private val live = Live(ThreadId("live"), "Place B", 61_999, null)
    private var current: Visit? = Visit(title, Idle, emptyList())
    private val opened = mutableListOf<ThreadId>()
    private fun install(declaration: Title?) = RecorderPlugin.forTitle(declaration, { current }) { visit, id ->
        assertSame(current, visit)
        opened.add(id)
    }
    private val plugin = assertNotNull(install(title))
    private fun list() = assertNotNull(plugin.home())

    @Test fun onlyDeclaredRecorderUsesTitleMetadataAndEmptyLine() {
        assertNull(install(null))
        assertNull(install(Title("A", "icon", "one\ntwo")))
        assertEquals("recorder", RecorderPlugin.KIND)
        assertSame(title, plugin.title)
        assertTrue(list().rows.isEmpty())
        assertEquals(title.emptyLine, list().emptyLine)
        assertFalse(plugin.open(list(), 0))
    }

    @Test fun selectorElapsedAndWrittenDurationStaySeparate() {
        current = Visit(title, live, emptyList(), "Date B")
        val running = list().rows.single()
        assertTrue(running.isLive)
        assertEquals("01:01", running.time())
        assertEquals("01:01", running.time(0))
        assertEquals("01:02", running.time(62_000))
        assertNotEquals(running.meterPhase(10, false), running.meterPhase(80, false))
        assertEquals(running.meterPhase(10, true), running.meterPhase(80, true))
        current = Visit(title, Idle, listOf(item.copy(thread = live.thread)))
        val done = list().rows.single()
        assertFalse(done.isLive)
        assertNull(done.meterPhase(0, false))
        assertEquals("19:08", done.time(Long.MAX_VALUE))
        assertNull(list().emptyLine)
    }

    @Test fun liveLeadsAndSeedsOpenLikeHistoryInStableStoryOrder() {
        val seed = item.copy(thread = ThreadId("seed"))
        val newer = item.copy(thread = ThreadId("new"), storyDate = "Date A", storyStartMs = 20)
        val mixed = mutableListOf(seed, newer, item)
        current = Visit(title, live, mixed, "Date B")
        mixed.clear()
        val expected = listOf(live.thread, newer.thread, seed.thread, item.thread)
        assertEquals(expected, list().rows.map { it.thread })
        assertEquals(listOf("Date B", "Date A", "Date Z", "Date Z"), list().rows.map { it.storyDate })
        for (index in expected.indices) {
            val page = list()
            assertTrue(plugin.open(page, index))
            assertFalse(plugin.open(page, index))
            current = Visit(title, live, listOf(seed, newer, item), "Date B")
        }
        assertEquals(expected, opened)
    }

    @Test fun staleEqualAndUnauthorizedPagesCannotNavigate() {
        current = Visit(title, Idle, listOf(item))
        val old = list()
        current = Visit(title, Idle, listOf(item))
        assertFalse(plugin.open(old, 0))
        val fresh = list()
        assertFalse(plugin.open(old, 0))
        assertFalse(plugin.open(fresh, -1))
        current = null
        assertFalse(plugin.open(fresh, 0))
        assertNull(plugin.home())
        current = Visit(Title(title.name, title.iconKey, title.emptyLine), Idle, listOf(item))
        assertNull(plugin.home())
        assertTrue(opened.isEmpty())
    }

    @Test fun missingDateAndConflictingIdentitiesWithholdTheList() {
        current = Visit(title, live, listOf(item))
        assertNull(plugin.home())
        current = Visit(title, live, listOf(item.copy(thread = live.thread)), "Date B")
        assertNull(plugin.home())
        current = Visit(title, Idle, listOf(item, item))
        assertNull(plugin.home())
        assertFailsWith<IllegalArgumentException> { item.copy(durationMs = -1) }
    }

    @Test fun aLostNavigationReceiptCannotRepeatDelivery() {
        var requests = 0
        val source = assertNotNull(RecorderPlugin.forTitle(title, { current }) { _, _ ->
            requests++
            error("uncertain")
        })
        current = Visit(title, Idle, listOf(item))
        val page = assertNotNull(source.home())
        assertFailsWith<IllegalStateException> { source.open(page, 0) }
        assertFalse(source.open(page, 0))
        assertNull(source.home())
        assertEquals(1, requests)
    }
}
