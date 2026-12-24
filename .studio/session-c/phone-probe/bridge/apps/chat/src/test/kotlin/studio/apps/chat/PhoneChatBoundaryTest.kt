package studio.apps.chat

import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.chat.thread.ReadTracking
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.VisitViewport
import studio.apps.chat.thread.unreadDivider
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.ui.phone.PhoneBoundaryProbe
import studio.ui.phone.plugin.PhoneHost
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// All numeric literals are independent inputs and expected results for the synthetic fixture.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhoneChatBoundaryTest {
    private val first = ThreadId("alpha")
    private val second = ThreadId("beta")
    private val chat = AppId("chat")
    private val texts = AppId("texts")
    private val owners = mapOf(first to chat, second to texts)
    private val items = mapOf(first to listOf(3L, 7L, 10L, 14L, 23L), second to listOf(8L))
    private val plugins =
        mapOf(
            chat to ChatPlugin(chat, ChatKind.CHAT, owners),
            texts to ChatPlugin(texts, ChatKind.MESSAGES, owners),
        )
    private val host =
        PhoneBoundaryProbe<ChatRoute>(owners, items, Lexicons.defaults) { app, route ->
            (plugins[app]?.route(route) as? ChatRoute.Thread)?.threadId
        }
    private val links = ChatLinks(host.title) { host.session.getValue(it) }
    private var selected: VisitViewport? = null
    private var visits = 0

    private fun open(
        thread: ThreadId,
        seq: Long? = null,
    ) {
        val link = checkNotNull(links.route(thread, seq))
        host.nav.open(link.app, link.stack.first())
        link.stack.drop(1).forEach(host.nav::push)
    }

    private fun selector(
        phone: PhoneBoundaryProbe<ChatRoute>,
        route: ChatRoute,
    ): VisitViewport? {
        if (route !is ChatRoute.Thread) return null
        val id = route.threadId
        val rows = phone.session.getValue(id)
        visits++
        val tracking = ReadTracking(id, rows, rows.filter { it > phone.through(id) }.toSet(), route.at, false)
        return VisitViewport(tracking, { phone.session.getValue(id).toSet() }, phone.services)
    }

    @Composable
    private fun render() {
        host.render { app, route ->
            plugins.getValue(app).chatContent(host, route, ::selector) { phone, resolved, visit ->
                DisposableEffect(visit) {
                    selected = visit
                    onDispose {
                        if (selected === visit) selected = null
                        visit?.close(SystemClock.uptimeMillis())
                    }
                }
                when (resolved) {
                    ChatRoute.List -> {
                        BasicText("List")
                    }

                    is ChatRoute.Info -> {
                        BasicText("Info")
                    }

                    is ChatRoute.Media -> {
                        BasicText("Media")
                    }

                    is ChatRoute.Thread -> {
                        visit?.tracking?.divider?.let { boundaryDivider(phone, it) }
                    }
                }
            }
        }
    }

    private fun display(
        id: ThreadId,
        visible: Set<Long>,
        visit: VisitViewport = checkNotNull(selected),
    ) {
        visit.display(visible, host.focused == id, SystemClock.uptimeMillis())
    }

    private fun waitMs(time: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(time))
    }

    @Test
    fun bannerOpensARealThreadWithABackStackAndStableDivider() {
        withConversation(content = { render() }) { view ->
            assertEquals(listOf("Locked"), view.chatTexts())
            assertFalse(host.tapBanner(first, 10L) { open(it, 10L) })
            host.unlock()
            assertTrue(host.tapBanner(first, 10L) { open(it, 10L) })
            view.settleChat()
            assertEquals(first, host.focused)
            assertFalse(host.tapBanner(first, 10L) { error("Focused thread reopened") })
            assertEquals(listOf("5 new messages"), view.chatTexts())
            assertEquals(10L, selected?.tracking?.takeHighlight())
            assertNull(selected?.tracking?.takeHighlight())
            display(first, setOf(3L, 7L, 10L, 999L))
            waitMs(299)
            assertTrue(host.writes.isEmpty())
            waitMs(1)
            assertEquals(listOf(first to 10L), host.writes)
            assertEquals(mapOf(chat to 2, texts to 1), host.appTotals)
            assertEquals(host.appTotals, plugins.mapValues { it.value.badge(host.counts) })
            view.settleChat()
            assertEquals(listOf("5 new messages"), view.chatTexts())
            assertEquals(1, visits)
            host.nav.back()
            view.settleChat()
            assertEquals(listOf("List"), view.chatTexts())
            assertNull(host.focused)
            host.nav.back()
            view.settleChat()
            assertEquals(listOf("Home"), view.chatTexts())
        }
    }

    @Test
    fun visibilityLossCancelsDeadlineAndNewRevealsKeepOriginalDivider() {
        host.unlock()
        open(first)
        withConversation(content = { render() }) { view ->
            display(first, setOf(3L))
            waitMs(299)
            display(first, emptySet())
            waitMs(301)
            assertTrue(host.writes.isEmpty())
            display(first, setOf(3L))
            waitMs(200)
            display(first, setOf(3L, 7L))
            waitMs(100)
            assertEquals(listOf(first to 3L), host.writes)
            waitMs(200)
            assertEquals(listOf(first to 3L, first to 7L), host.writes)
            host.reveal(first, 34L)
            view.settleChat()
            assertEquals(listOf("5 new messages"), view.chatTexts())
            display(first, setOf(10L, 14L, 23L, 34L))
            waitMs(300)
            display(first, setOf(34L))
            waitMs(400)
            assertEquals(listOf(first to 3L, first to 7L, first to 34L), host.writes)
            assertEquals(0, host.appTotals[chat])
            assertEquals(1, visits)
        }
    }

    @Test
    fun focusLossWithoutAListEventCancelsTimers() {
        host.unlock()
        open(first)
        val visit = checkNotNull(selector(host, ChatRoute.Thread(first)))
        val interruptions: List<Pair<() -> Unit, () -> Unit>> =
            listOf(
                host::lock to host::unlock,
                { host.foreground(false) } to { host.foreground(true) },
                { host.nav.showSurface("Cover") } to host.nav::back,
                { host.nav.push(ChatRoute.Info(first)) } to host.nav::back,
                { host.nav.push(ChatRoute.Media(first, 7L)) } to host.nav::back,
            )
        for ((interrupt, resume) in interruptions) {
            display(first, setOf(3L), visit)
            waitMs(299)
            interrupt()
            assertNull(host.focused)
            waitMs(1)
            resume()
            assertEquals(first, host.focused)
            waitMs(300)
            assertTrue(host.writes.isEmpty())
        }
        display(first, setOf(3L), visit)
        waitMs(300)
        assertEquals(listOf(first to 3L), host.writes)
    }

    @Test
    fun swappingOwnersAndReopeningPreservesProgressWithoutLeakingMarks() {
        host.unlock()
        open(first)
        withConversation(content = { render() }) { view ->
            val original = checkNotNull(selected)
            display(first, setOf(3L, 7L))
            waitMs(300)
            display(first, setOf(10L))
            waitMs(299)
            open(second)
            view.settleChat()
            display(first, setOf(10L), original)
            display(second, setOf(8L))
            waitMs(300)
            assertEquals(listOf(first to 7L, second to 8L), host.writes)
            assertEquals(mapOf(chat to 3, texts to 0), host.appTotals)
            open(first)
            view.settleChat()
            assertEquals(listOf("3 new messages"), view.chatTexts())
            assertEquals(10L, selected?.tracking?.anchor?.seq)
            display(first, setOf(10L, 14L, 23L))
            waitMs(300)
            assertEquals(mapOf(chat to 0, texts to 0), host.appTotals)
            assertEquals(listOf(first to 7L, second to 8L, first to 23L), host.writes)
        }
    }

    @Test
    fun unownedRoutesResolveToListAndNeverGainThreadFocus() {
        host.unlock()
        host.nav.open(chat, ChatRoute.Thread(second))
        withConversation(content = { render() }) { view ->
            assertEquals(listOf("List"), view.chatTexts())
            assertNull(host.focused)
            assertEquals(0, visits)
            host.nav.open(texts, ChatRoute.Thread(second))
            view.settleChat()
            assertEquals(second, host.focused)
            assertEquals(listOf("1 new message"), view.chatTexts())
            host.nav.back()
            view.settleChat()
            assertEquals(listOf("Home"), view.chatTexts())
        }
    }

    @Test
    fun delayedCallbackAfterSameThreadReopenCannotAdvanceWatermark() {
        host.unlock()
        open(first)
        withConversation(content = { render() }) { view ->
            val earlier = checkNotNull(selected)
            host.nav.back()
            view.settleChat()
            open(first)
            view.settleChat()
            assertTrue(earlier !== selected)
            display(first, setOf(23L), earlier)
            waitMs(300)
            assertTrue(host.writes.isEmpty(), "The discarded visit marked a reopened thread")
            display(first, setOf(3L))
            waitMs(300)
            assertEquals(listOf(first to 3L), host.writes)
        }
    }

    @Test
    fun disposedShellCannotEmitAtThePendingDeadline() {
        host.unlock()
        open(first)
        withConversation(content = { render() }) {
            display(first, setOf(3L))
            waitMs(299)
        }
        waitMs(300)
        assertTrue(host.writes.isEmpty(), "A detached screen marked a row read")
    }
}

@Composable
private fun boundaryDivider(
    host: PhoneHost<*, *, *, *, *, *>,
    divider: UnreadDivider,
) {
    unreadDivider(divider, ChatStrings(host.lex)::divider, TextStyle.Default)
}
