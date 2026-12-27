package studio.ui.phone

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NotifyEdgeTest : BannerFixture() {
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
    fun tapOnExitingBannerWins() =
        mounted { view ->
            current.value = null
            view.settleShell(3)
            val press = view.tapAction()
            assertTrue(press())
            assertFalse(press())
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open("thread")), actions)
        }

    @Test
    fun resizingUsesNewColumnBounds() =
        mounted { view ->
            view.gesture(20f, 60f)
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open(notice.context)), actions)
            current.value = second
            view.settleShell(50)
            view.resizeShell(840, 640)
            view.gesture(20f, 60f)
            assertEquals(1, actions.size)
            view.gesture(580f, 60f)
            assertEquals(2, actions.size)
            assertEquals(BannerAction.Open(second.context), actions.last())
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
