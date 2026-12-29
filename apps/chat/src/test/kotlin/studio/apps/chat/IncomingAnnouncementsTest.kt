package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.rememberIncomingAnnouncements
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

private class AnnouncementHost(
    override val title: String,
) : PhoneHost<Unit, String, Unit, ChatRoute, Unit, Unit> {
    override val lex = Lexicons.defaults
    override val session = Unit
    override val services = Unit
    override val nav: PhoneNavigator<ChatRoute, Unit> get() = error("Unexpected navigation")

    override fun intent(intent: Unit): Unit = error("Unexpected input")

    override fun cue(id: String): Unit = error("Unexpected cue")
}

// Active milliseconds straddle the one-second boundary on a still-mounted Compose activity.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class IncomingAnnouncementsTest {
    private val app = AppId("chat")
    private val thread = ThreadId("sample")
    private val plugin = ChatPlugin(app, ChatKind.CHAT, mapOf(thread to app))
    private val owner = mutableStateOf(AnnouncementHost("First"))
    private val focused = mutableStateOf(true)
    private val output = mutableListOf<String>()
    private var observed: IncomingAnnouncements? = null
    private val queue get() = checkNotNull(observed)

    private fun mounted(check: (ComposeView) -> Unit) {
        withConversation(content = {
            plugin.chatContent(owner.value, ChatRoute.Thread(thread), { host, _ -> host.lex }) { _, _, words ->
                val current = rememberIncomingAnnouncements(words, focused.value, output::add)
                SideEffect { observed = current }
            }
        }, check = check)
    }

    @Test
    fun pausingAtNineHundredNinetyNineMillisecondsDropsTheBatchWithoutAFrame() {
        mounted { view ->
            val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
            assertEquals(Lifecycle.State.RESUMED, lifecycle.currentState)
            queue.add(0, true, "Guest") { "Before" }
            queue.advance(999, true)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            queue.advance(1000, true)
            assertTrue(output.isEmpty())
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            queue.add(1100, true, "Guest") { "While paused" }
            queue.advance(2200, true)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            assertOnlyFreshContent()
        }
    }

    @Test
    fun accessibilityFocusLossDropsQueuedAndUnfocusedContent() {
        mounted { view ->
            queue.add(0, true, "Guest") { "Before" }
            focused.value = false
            view.settleChat()
            focused.value = true
            view.settleChat()
            queue.advance(1000, true)
            assertTrue(output.isEmpty())
            focused.value = false
            view.settleChat()
            queue.add(1100, true, "Guest") { "Elsewhere" }
            focused.value = true
            view.settleChat()
            assertOnlyFreshContent()
        }
    }

    @Test
    fun sameAppThreadAndLexiconDoNotRetainSpeechAcrossTitles() {
        mounted { view ->
            val previous = queue
            previous.add(0, true, "Guest") { "Earlier title" }
            owner.value = AnnouncementHost("Second")
            view.settleChat()
            assertNotSame(previous, queue)
            previous.advance(1000, true)
            previous.add(1100, true, "Guest") { "Late callback" }
            previous.advance(2100, true)
            assertOnlyFreshContent()
        }
        queue.add(5000, true, "Guest") { "Disposed" }
        queue.advance(6000, true)
        assertEquals(1, output.size)
    }

    private fun assertOnlyFreshContent() {
        queue.advance(3000, true)
        assertTrue(output.isEmpty())
        queue.add(3100, true, "Guest") { "Fresh" }
        queue.advance(4100, true)
        val expected = Lexicons.defaults.text(LexKeys.LIVE_ANNOUNCE, "sender" to "Guest", "body" to "Fresh")
        assertEquals(listOf(expected), output)
    }
}
