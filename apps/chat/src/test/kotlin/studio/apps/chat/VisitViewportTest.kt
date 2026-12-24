package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.arrivalDistance
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.timeline.ArrivalKind
import studio.apps.chat.timeline.AutoScroll
import studio.apps.chat.timeline.NewRows
import studio.apps.chat.timeline.ScrollRequest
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
    private val open = ConversationFocus(owner, false)
    private val observed = mutableListOf<Pair<Set<Long>, Long>>()
    private var time = 0L
    private val viewport =
        VisitViewport(owner) { rows ->
            try {
                rows.collect { observed.add(it to time) }
            } finally {
                observed.add(emptySet<Long>() to time)
            }
        }

    @Test
    fun closingAnEarlierVisitInvalidatesEvenDelayedReportsForTheSameThread() {
        val earlier = mutableStateOf(setOf(7L))
        val departed = mutableStateOf(false)
        withConversation(content = {
            if (!departed.value) observeVisitViewport(viewport, open) { earlier.value }
        }) { view ->
            time = 299L
            departed.value = true
            view.settleChat()
        }
        time = 300L
        withConversation(content = {
            observeVisitViewport(viewport, open) { setOf(2L) }
        }) { view ->
            earlier.value = setOf(11L)
            view.settleChat()
            assertEquals(listOf(setOf(7L) to 0L, emptySet<Long>() to 299L, setOf(2L) to 300L), observed)
        }
    }

    @Test
    fun coveredArrivalsWaitForAnActualDisplayAndDisposalEndsExposure() {
        val focus = mutableStateOf(open)
        val current = mutableStateOf(setOf(2L))
        val scroll = AutoScroll()
        withConversation(content = { observeVisitViewport(viewport, focus.value) { current.value } }) { view ->
            assertEquals(listOf(setOf(2L) to 0L), observed)
            time = 290L
            focus.value = open.copy(coveredByViewerOrInfo = true)
            view.settleChat()
            assertEquals(emptySet<Long>() to 290L, observed.last())
            val distance = arrivalDistance(focus.value.coveredByViewerOrInfo, false) { 0f }
            assertEquals(ScrollRequest.Stay, scroll.reveal(11L, ArrivalKind.INCOMING, distance))
            assertEquals(NewRows(11L, 1), scroll.chip)
            current.value = setOf(11L)
            time = 500L
            view.settleChat()
            assertEquals(2, observed.size)
            focus.value = open
            view.settleChat()
            assertEquals(setOf(11L) to 500L, observed.last())
            time = 530L
            current.value = setOf(11L, 23L)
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
        val shown = mutableStateOf(initial)
        val focus = mutableStateOf(open.copy(visibleThread = other))
        withConversation(content = {
            observeVisitViewport(viewport, focus.value) { shown.value }
        }) { view ->
            assertTrue(observed.isEmpty())
            focus.value = open
            view.settleChat()
            shown.value = setOf(7L)
            view.settleChat()
            assertEquals(listOf(initial to 0L, setOf(7L) to 0L), observed)
            time = 250L
            focus.value = open.copy(visibleThread = null)
            view.settleChat()
            assertEquals(emptySet<Long>() to 250L, observed.last())
            focus.value = open
            shown.value = initial
            time = 350L
            view.settleChat()
            assertEquals(initial to 350L, observed.last())
            focus.value = open.copy(visibleThread = other)
            view.settleChat()
            assertEquals(emptySet<Long>() to 350L, observed.last())
        }
        assertEquals(5, observed.size)
    }
}
