package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.shell.PhoneMount
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.sessionShell
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionShellTest {
    private val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Incoming")))
    private val fixture = NoticeProgram(ops, follow = true)
    private val released = mutableListOf<Long>()
    private val runs = mutableListOf<PhoneMount<ThreadId, Unit, PlaybackServices>>()
    private val routes =
        PluginRoutes<ThreadId, Unit>(
            { (it as? OpContext.InThread)?.let { thread -> PhoneRoute.App(app, thread.id) } },
            { _, thread -> thread },
            {},
        )
    private val slots =
        ShellSlots<ThreadId>(
            { BasicText("Locked") },
            { BasicText("Home") },
            { BasicText("Thread") },
            { BasicText("Scene") },
            {},
        )

    private fun create(
        session: TitleSession,
        state: SessionState,
    ): PhoneMount<ThreadId, Unit, PlaybackServices> {
        val controller = ShellController(PhoneUiState<ThreadId>(), {}, {}, {})
        val generation = state.playback
        val services =
            object : PlaybackServices {
                override fun close() {
                    released.add(generation)
                }
            }
        return controller
            .mount<ThreadId, Unit, PlaybackServices>(session, fixture.title, routes, services, {
            })
            .also { runs.add(it) }
    }

    @Test
    fun restartDisposesExactlyOnceAndTheOldPluginCannotNavigateOrStealFocus() {
        val simulation =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, fixture.title, fixture.episode, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        simulation.use { time ->
            val actor = time.director
            time.advance(START)
            val first = actor.state.value.playback
            withShell({ sessionShell(PhoneSession(actor), { create(actor, it) }, { OPEN }) { slots } }) { view ->
                val old = runs.single()
                unlock(time, view)
                actor.intent(Intent.StartEpisode(fixture.episode.header.episode))
                time.advance(START)
                view.settleShell()
                assertEquals(listOf(first), released)
                assertEquals(listOf("Locked"), view.shellText())
                assertFalse(old.host.attachedTo(actor))
                unlock(time, view)
                old.navigation.focus(null)
                old.host.nav.home()
                old.host.close()
                time.advance(START)
                view.settleShell()
                assertEquals(chat, actor.state.value.director.focus)
                assertEquals(listOf("Thread"), view.shellText())
                assertTrue(runs.last().host.attachedTo(actor))
            }
            assertEquals(listOf(first, first.inc()), released)
        }
    }

    private fun unlock(
        time: VirtualDirector<TitleSession, SessionState>,
        view: ComposeView,
    ) {
        val actor = time.director
        actor.intent(
            Intent.Unlock(
                actor.state.value.director.notices
                    .single(),
            ),
        )
        runs.last().navigation.open(chat)
        time.advance(START)
        view.settleShell()
        time.advance(START)
        assertEquals(listOf("Thread"), view.shellText())
    }

    private companion object {
        const val START = 0L
        const val OPEN = 1f
    }
}
