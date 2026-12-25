package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.earlierMessageGrant
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EarlierMessageTest {
    private val plan = ProofPacks()
    private val words = Lexicons.layered(plan.title.lexicon).value
    private val action = plan.episode.interactions.indexOfFirst { it.present == Presentation.ACTION }
    private val target =
        plan.episode.interactions[action]
            .options
            .first()
            .targets
            .filterIsInstance<Target.Thread>()
            .single()
    private val thread =
        plan.title.cast.threads
            .single { it.id == target.id }
    private val chat = ChatPlugins.forTitle(plan.title).single { it.kind == "chat" }
    private val route = AppRoute(thread.host, thread.id)
    private val source = words.text(LexKeys.CHAT_EARLIER_MESSAGE)
    private val save = words.text(LexKeys.EVIDENCE_SAVE)

    @Test
    fun onlyAnExplicitLiveConfirmationSavesTheEarlierMessage() {
        ExchangeSlot(plan.title, plan.episode).use { slot ->
            val session = slot.open()
            slot.replayTo(session, plan.episode, Presentation.ACTION)
            slot.timer.toOffer(session)
            val before = slot.committed(session)
            val id = assertNotNull(session.state.value.earlierMessageGrant(thread.id))
            val graph = InstalledChat(session, plan.title, plan.episode)
            val mounted = mutableStateOf(true)
            withConversation(ChatViewport(scale = LARGE), {
                StudioTheme(reduceMotion = true) { if (mounted.value) chat.Screen(route, graph.host) }
            }) { view ->
                view.awaitHistory(slot.timer)
                view.dismissSource()
                assertEquals(before, slot.committed(session))
                val stale = view.openMenu()
                mounted.value = false
                view.layoutChat()
                assertFalse(stale())
                slot.timer.advanceUntilIdle()
                assertEquals(before, slot.committed(session))
                mounted.value = true
                view.awaitHistory(slot.timer)
                val confirm = view.openMenu()
                view.scrollDuringMenu(session, slot.timer)
                assertTrue(confirm())
                assertFalse(confirm())
                slot.timer.advanceUntilIdle()
                // The save precedes the visible grant. Follow its notice before asserting the arrival.
                slot.timer.settle(session)
                view.layoutChat()
                assertFalse(source in view.visibleLabels())
            }
            assertEquals(before + Input.PinIt(id), slot.committed(session))
            assertNull(session.state.value.earlierMessageGrant(thread.id))
            assertEquals(id, assertNotNull(session.state.value.pinArrival(id)).row.pin)
            graph.host.close()
            slot.release(session)
        }
    }

    private fun ProofTime.toOffer(session: TitleSession) {
        val open = assertNotNull(session.state.value.interaction)
        assertEquals(target, open.actTargets.filterIsInstance<Target.Thread>().single())
        assertNull(session.state.value.earlierMessageGrant(thread.id))
        val before = session.state.value.committedInputs
        session.intent(Intent.Play(Input.Act(target)))
        settle(session)
        assertEquals(before.inc(), session.state.value.committedInputs)
        session.intent(Intent.Route("app/${thread.host.value}", thread.id, session.state.value.playback))
        session.intent(Intent.Focus(OpContext.InThread(thread.id)))
        advanceUntilIdle()
        assertNull(session.state.value.lastRejection)
    }

    private fun ComposeView.scrollDuringMenu(
        session: TitleSession,
        time: ProofTime,
    ) {
        val before = session.state.value
        val last = before.view.items(OpContext.InThread(thread.id)).last()
        val anchor = ScrollAnchor(last.seq, OFFSET)
        session.intent(Intent.Scroll(thread.id, anchor, before.playback, TARGET.toInt()))
        time.advanceUntilIdle()
        layoutChat()
        val current = session.state.value
        assertNotSame(before, current)
        assertSame(before.view, current.view)
        assertEquals(anchor, current.viewState.scroll[thread.id])
        assertTrue(save in visibleLabels())
    }

    private fun ComposeView.awaitHistory(time: ProofTime) {
        layoutChat()
        time.advanceUntilIdle()
        layoutChat()
        time.advanceUntilIdle()
        layoutChat()
        assertTrue(source in visibleLabels())
    }

    private fun ComposeView.dismissSource() {
        SemanticDriver(this).tap(source)
        layoutChat()
        assertTrue(save in visibleLabels())
        val dismiss = chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
        assertTrue(dismiss())
        layoutChat()
        assertTrue(source in visibleLabels())
        assertFalse(save in visibleLabels())
    }

    private fun ComposeView.openMenu(): () -> Boolean {
        val label = button(source)
        assertTrue(label.boundsInRoot.height >= TARGET)
        val hold = assertNotNull(label.config[SemanticsActions.OnLongClick].action)
        assertTrue(hold())
        layoutChat()
        return assertNotNull(button(save).config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.button(label: String) =
        chatNodes().single {
            val text = it.config.getOrNull(SemanticsProperties.Text).orEmpty()
            val matches = it.chatLabel() == label || text.any { line -> line.text == label }
            matches && !it.boundsInRoot.isEmpty && it.config.contains(SemanticsActions.OnClick)
        }

    private companion object {
        const val TARGET = 48f
        const val OFFSET = 1
        const val LARGE = 1.3f
    }
}
