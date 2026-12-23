package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitRows
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals

// A 299 ms interrupted exposure must end before a possible 300 ms read deadline.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class VisitPauseTest {
    @Test
    fun pausingAMountedActivityEndsExposureAndResumesOnlyCurrentRows() {
        val owner = ThreadId("current")
        val focus = ConversationFocus(owner, false, 0f)
        val revealed = setOf(2L, 7L)
        val rows = mutableStateOf(VisitRows(setOf(2L), revealed))
        val tracking = ReadTracking(owner, revealed.toList(), revealed, null, false)
        val output = mutableListOf<Pair<Set<Long>, Long>>()
        var now = 0L
        val viewport = VisitViewport(owner, tracking, { now }) { _, shown, time -> output.add(shown to time) }
        withConversation(content = {
            observeVisitViewport(viewport, focus) { rows.value }
        }) { view ->
            val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
            assertEquals(listOf(setOf(2L) to 0L), output)
            now = 299
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            assertEquals(emptySet<Long>() to 299L, output.last())
            now = 300
            rows.value = VisitRows(setOf(7L, 8L), revealed)
            view.settleChat()
            assertEquals(2, output.size)
            now = 700
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            view.settleChat()
            assertEquals(setOf(7L) to 700L, output.last())
            now = 800
        }
        assertEquals(emptySet<Long>() to 800L, output.last())
        assertEquals(4, output.size)
    }
}
