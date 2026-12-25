package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.engine.director.Receipt as SignalReceipt

/** The script writes the minutes of both messages and none for delivery or reading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ReceiptsUiTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()
    private val people = fixture.cast.contacts.associateBy { it.kind }
    private val player = people.getValue(ContactKind.ME).id
    private val peer = people.getValue(ContactKind.PERSON).id
    private val pack =
        EpisodePack(
            fixture.pack.header,
            listOf(
                Op.Enter(fixture.context),
                Op.Say(player, Body.Text(MINE), StoryInstant(SENT_AT)),
                Op.Say(peer, Body.Text(THEIRS), StoryInstant(ANSWERED_AT)),
                Op.Say(player, Body.Text("Next")),
                Op.Lock("End", true),
            ),
        )

    @Test
    fun thePageOfAnOwnMessageSaysDeliveredAndThenReadWithoutAMinute() =
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(fixture.context))
            time.until { it.director.ready != null }
            session.intent(Intent.Play(Input.Send))
            time.until { it.view.items(fixture.context).size == MINE_ONLY }
            val graph = InstalledChat(session, fixture.title, pack)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            withConversation(ChatViewport(), content = {
                StudioTheme { plugin.Screen(AppRoute(thread.host, thread.id), graph.host) }
            }) { view ->
                view.openPage(MINE)
                assertEquals(listOf(SENT), view.states())
                time.until { SignalReceipt.DELIVERED in it.director.receipts.values }
                view.settleChat(SETTLED)
                assertEquals(listOf(SENT, "Delivered"), view.states())
                time.until { SignalReceipt.READ in it.director.receipts.values }
                view.settleChat(SETTLED)
                assertEquals(listOf(SENT, "Delivered", "Read"), view.states())
                time.until { it.view.items(fixture.context).size > MINE_ONLY }
                view.closePage()
                view.openPage(THEIRS)
                assertTrue(view.states().single().startsWith("Sent "))
            }
        }

    private fun MediaSession.until(reached: (SessionState) -> Boolean) {
        val deadline = nowMs + TIMEOUT_MS
        while (!reached(director.state.value)) {
            check(nowMs < deadline)
            advance(STEP_MS)
        }
    }

    private fun ComposeView.openPage(message: String) {
        settleChat(SETTLED)
        SemanticDriver(this).hold(message)
        settleChat(SETTLED)
        SemanticDriver(this).tap("Message info")
        settleChat(SETTLED)
    }

    private fun ComposeView.closePage() {
        val dismiss = chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
        assertTrue(dismiss())
        settleChat(SETTLED)
    }

    /** What the page says about the message, not what the conversation behind it says. */
    private fun ComposeView.states(): List<String> =
        chatTexts().filter { line -> listOf("Sent", "Delivered", "Read").any(line::startsWith) }

    private companion object {
        const val MINE = "My message"
        const val THEIRS = "The answer"
        const val SENT_AT = 50L
        const val ANSWERED_AT = 54L
        const val SENT = "Sent 1 Jan 1970 · 00:50"
        const val MINE_ONLY = 1
        const val SETTLED = 30
        const val TIMEOUT_MS = 60_000L
        const val STEP_MS = 10L
    }
}
