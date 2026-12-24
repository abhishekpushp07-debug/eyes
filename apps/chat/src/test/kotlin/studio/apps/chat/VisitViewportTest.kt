package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ArrivalRoute
import studio.apps.chat.live.ArrivalRouting
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitRows
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.timeline.AutoScroll
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The visit, exposed rows and clock readings are independently specified test vectors.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class VisitViewportTest {
    private val owner = ThreadId("first")
    private val other = ThreadId("second")
    private val initial = setOf(2L, 7L)
    private val tracking = ReadTracking(owner, initial.toList(), initial, null, false)
    private val open = ConversationFocus(owner, false, 0f)
    private val observed = mutableListOf<Pair<Set<Long>, Long>>()
    private var time = 0L
    private val viewport =
        VisitViewport(owner, tracking, { time }) { id, rows, now ->
            assertEquals(owner, id)
            observed.add(rows to now)
        }

    @Test
    fun closingAnEarlierVisitInvalidatesEvenDelayedReportsForTheSameThread() {
        val earlier = viewport.Binding()
        val rows = VisitRows(setOf(7L, 11L), initial)
        earlier.display(rows)
        time = 299L
        earlier.close()
        time = 300L
        val reopened = viewport.Binding()
        reopened.display(VisitRows(setOf(2L), initial))
        earlier.display(rows)
        earlier.close()
        assertEquals(listOf(setOf(7L) to 0L, emptySet<Long>() to 299L, setOf(2L) to 300L), observed)
    }

    @Test
    fun coveredArrivalsWaitForAnActualDisplayAndDisposalEndsExposure() {
        val focus = mutableStateOf(open)
        val current = mutableStateOf(VisitRows(setOf(2L), initial))
        val router = ArrivalRouting(owner, AutoScroll()) {}
        withConversation(content = { observeVisitViewport(viewport, focus.value) { current.value } }) { view ->
            assertEquals(listOf(setOf(2L) to 0L), observed)
            time = 290L
            focus.value = open.copy(coveredByViewerOrInfo = true)
            view.settleChat()
            assertEquals(emptySet<Long>() to 290L, observed.last())
            assertEquals(ArrivalRoute.NewRowsChip, router.route(11L, focus.value))
            current.value = VisitRows(setOf(11L, 23L), initial + 11L)
            time = 500L
            view.settleChat()
            assertEquals(2, observed.size)
            focus.value = open
            view.settleChat()
            assertEquals(setOf(11L) to 500L, observed.last())
            time = 530L
            current.value = current.value.copy(revealed = initial + 11L + 23L)
            view.settleChat()
            assertEquals(setOf(11L, 23L) to 530L, observed.last())
            assertEquals(UnreadDivider(2L, 2), tracking.divider)
            time = 580L
        }
        assertEquals(emptySet<Long>() to 580L, observed.last())
        assertEquals(5, observed.size)
    }

    @Test
    fun scrollingKeepsTheBindingWhileAppAndThreadChangesReleaseIt() {
        val focus = mutableStateOf(open.copy(visibleThread = other))
        withConversation(content = {
            observeVisitViewport(viewport, focus.value) { VisitRows(initial, initial) }
        }) { view ->
            assertTrue(observed.isEmpty())
            focus.value = open
            view.settleChat()
            focus.value = open.copy(distanceDp = 900f)
            view.settleChat()
            assertEquals(listOf(initial to 0L), observed)
            time = 250L
            focus.value = open.copy(visibleThread = null)
            view.settleChat()
            assertEquals(emptySet<Long>() to 250L, observed.last())
            focus.value = open
            time = 350L
            view.settleChat()
            assertEquals(initial to 350L, observed.last())
            focus.value = open.copy(visibleThread = other)
            view.settleChat()
            assertEquals(emptySet<Long>() to 350L, observed.last())
        }
        assertEquals(4, observed.size)
    }
}
