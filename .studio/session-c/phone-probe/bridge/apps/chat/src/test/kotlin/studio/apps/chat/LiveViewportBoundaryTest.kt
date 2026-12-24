package studio.apps.chat

import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitRows
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.apps.chat.thread.unreadDivider
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.ui.phone.PhoneBoundaryProbe
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The clock, sparse ids and expected results are deliberately external to the implementation.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiveViewportBoundaryTest {
    private val app = AppId("chat")
    private val thread = ThreadId("one")
    private val owners = mapOf(thread to app)
    private val items = mapOf(thread to listOf(2L, 7L))
    private val plugin = ChatPlugin(app, ChatKind.CHAT, owners)
    private val covered = mutableStateOf(false)
    private val displayed = mutableStateOf(setOf(2L, 7L, 11L))
    private val events = mutableListOf<Pair<Set<Long>, Long>>()
    private val host =
        PhoneBoundaryProbe<ChatRoute>(owners, items, Lexicons.defaults) { owner, requested ->
            if (owner == app) (plugin.route(requested) as? ChatRoute.Thread)?.threadId else null
        }

    private fun visit(): Pair<ReadTracking, VisitViewport> {
        val rows = host.session.getValue(thread)
        val tracking = ReadTracking(thread, rows, rows.toSet(), null, false)
        val viewport =
            VisitViewport(thread, tracking, SystemClock::uptimeMillis) { id, visible, at ->
                events.add(visible to at)
                host.services(id, visible, at)
            }
        return tracking to viewport
    }

    @Composable
    private fun render() {
        host.render { _, route ->
            plugin.chatContent(host, route, { _, _ -> visit() }) { phone, _, state ->
                val (tracking, viewport) = state
                tracking.divider?.let { unreadDivider(it, ChatStrings(phone.lex)::divider, TextStyle.Default) }
                val focus = ConversationFocus(host.focused, covered.value, 0f)
                observeVisitViewport(viewport, focus) {
                    VisitRows(displayed.value, phone.session.getValue(thread).toSet())
                }
            }
        }
    }

    private fun waitFromLast(ms: Long) {
        val remaining = events.last().second + ms - SystemClock.uptimeMillis()
        assertTrue(remaining >= 0L, "Clock passed test boundary")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(remaining))
    }

    @Test
    fun thePublishedBindingDrivesRealDeadlinesAndCancelsThemWhenDetached() {
        host.unlock()
        host.nav.open(app, ChatRoute.List)
        host.nav.push(ChatRoute.Thread(thread))
        withConversation(content = { render() }) { view ->
            assertEquals(setOf(2L, 7L), events.single().first)
            waitFromLast(299L)
            assertTrue(host.writes.isEmpty())
            waitFromLast(300L)
            assertEquals(listOf(thread to 7L), host.writes)
            host.reveal(thread, 11L)
            view.settleChat()
            assertEquals(setOf(2L, 7L, 11L), events.last().first)
            covered.value = true
            view.settleChat()
            assertTrue(events.last().first.isEmpty())
            waitFromLast(500L)
            assertEquals(listOf(thread to 7L), host.writes)
            covered.value = false
            view.settleChat()
            assertEquals(listOf("2 new messages"), view.chatTexts())
            waitFromLast(300L)
            assertEquals(listOf(thread to 7L, thread to 11L), host.writes)
            displayed.value = setOf(14L)
            host.reveal(thread, 14L)
            view.settleChat()
            assertEquals(setOf(14L), events.last().first)
            waitFromLast(299L)
        }
        assertTrue(events.last().first.isEmpty())
        waitFromLast(500L)
        assertEquals(listOf(thread to 7L, thread to 11L), host.writes)
        assertEquals(1, host.appTotals[app])
    }
}
