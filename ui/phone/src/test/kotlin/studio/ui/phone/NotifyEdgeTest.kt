package studio.ui.phone

import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class NotifyEdgeTest {
    private val first = Arrival(10L, "one", "A", "First")
    private val second = Arrival(11L, "two", "B", "Second")
    private val selection = NoticeSelection(listOf(first), BadgeCounts())
    private val empty = NotificationCenter<String>()

    @Test
    fun appTransitionDefersTheWholeDisplayInterval() {
        val waiting = empty.advance(selection, 0L, BannerWindow(openingApp = true))
        assertNull(waiting.banner)
        val shown = waiting.advance(selection, 800L)
        assertEquals(first, shown.banner)
        assertEquals(4_800L, shown.queue.deadlineMs())
    }

    @Test
    fun simultaneousArrivalsFollowSequenceDespiteInputOrder() {
        val both = selection.copy(notices = listOf(second, first))
        val shown = empty.advance(both, 0L)
        assertEquals(first, shown.banner)
        assertEquals(second, shown.advance(both, 1_200L).banner)
        assertEquals(listOf(second, first), shown.lockStack.map { it.newest })
    }

    @Test
    fun backgroundDropsOnlyTheFloatingCopy() {
        val shown = empty.advance(selection, 0L)
        val background = shown.advance(selection, 200L, BannerWindow(foreground = false))
        assertEquals(shown.lockStack, background.lockStack)
        assertNull(background.banner)
        assertNull(background.advance(selection, 400L).banner)
    }

    @Test
    fun missingPluginWarnsWithoutLoggingContextAndReturnsHome() {
        val log = mutableListOf<String>()
        BannerAction.Open("context").route(false, { log.add(it) }, { log.add("home") }, { log.add("warning") })
        assertEquals(listOf("warning", "home"), log)
        log.clear()
        BannerAction.Open("context").route(true, { log.add(it) }, { log.add("home") }, { log.add("warning") })
        assertEquals(listOf("context"), log)
    }
}
