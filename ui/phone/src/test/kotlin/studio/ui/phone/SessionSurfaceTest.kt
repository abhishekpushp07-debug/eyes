package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.sessionSurface
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionSurfaceTest {
    private val incoming = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Incoming")))
    private val fixture = NoticeProgram(incoming, follow = false)
    private val routes = PluginRoutes<String, Unit>({ null }, { _, _ -> null }, {})
    private val controller = ShellController(PhoneUiState<String>(locked = false), {}, {}, {})

    private fun active(): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.title, fixture.episode, clock, dispatcher = worker)
            },
            { it.state },
        ).also { time ->
            time.advance(START)
            val actor = time.director
            actor.intent(Intent.SetPace(Pace.INSTANT))
            actor.intent(
                Intent.Unlock(
                    actor.state.value.director.notices
                        .single(),
                ),
            )
            time.advanceUntilIdle()
            actor.intent(Intent.Focus(null))
            time.advanceUntilIdle()
        }

    @Test
    fun pausedAnswerCanRetryButDoublePressCommitsOnlyOnce() {
        active().use { time ->
            val actor = time.director
            val prompt = assertNotNull(actor.state.value.interaction)
            val request = SurfaceRequest("dialog", prompt, SurfaceStyle.Full, required = true, canPin = false)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val sheet = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            sheet.present()
            val original = assertNotNull(controller.state.modal)
            actor.intent(Intent.Pause)
            sheet.choose(FIRST)
            time.advanceUntilIdle()
            assertSame(original, controller.state.modal)
            actor.intent(Intent.Resume)
            time.advanceUntilIdle()
            sheet.choose(FIRST)
            sheet.choose(FIRST)
            time.advanceUntilIdle()
            assertNull(controller.state.modal)
            assertEquals(SessionStatus.EPISODE_ENDED, actor.state.value.status)
            assertNull(actor.state.value.lastRejection)
            mount.host.close()
        }
    }

    @Test
    fun anAcceptedAnswerCannotDismissASuccessorWithTheSameKey() {
        active().use { time ->
            val actor = time.director
            val prompt = assertNotNull(actor.state.value.interaction)
            val request = SurfaceRequest("dialog", prompt, SurfaceStyle.Sheet, required = true, canPin = false)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val first = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            val next = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            first.present()
            first.choose(FIRST)
            next.present()
            val successor = assertNotNull(controller.state.modal)
            time.advanceUntilIdle()
            assertSame(successor, controller.state.modal)
            assertEquals(SessionStatus.EPISODE_ENDED, actor.state.value.status)
            next.choose(FIRST)
            time.advanceUntilIdle()
            assertSame(successor, controller.state.modal)
            mount.host.close()
        }
    }

    @Test
    fun cancellingThePageRetiresItsOverlayAndDisablesRetainedControls() {
        active().use { time ->
            val actor = time.director
            val prompt = assertNotNull(actor.state.value.interaction)
            val request = SurfaceRequest("dialog", prompt, SurfaceStyle.Sheet, required = true, canPin = false)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val page = CoroutineScope(time.scope.coroutineContext + Job())
            val old = assertNotNull(mount.sessionSurface(actor, request, page))
            old.present()
            assertNotNull(controller.state.modal)
            page.cancel()
            old.choose(FIRST)
            time.advanceUntilIdle()
            assertNull(controller.state.modal)
            assertEquals(prompt, actor.state.value.interaction)
            assertNull(mount.sessionSurface(actor, request, page))
            old.present()
            assertNull(controller.state.modal)
            mount.host.close()
        }
    }

    private companion object {
        const val FIRST = 0
        const val START = 0L
    }
}
