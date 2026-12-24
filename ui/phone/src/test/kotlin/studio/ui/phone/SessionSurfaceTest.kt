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
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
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
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionSurfaceTest {
    private val incoming = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Incoming")))
    private val fixture = NoticeProgram(incoming, follow = false)
    private val routes = PluginRoutes<String, Unit>({ null }, { _, _ -> null }, {})
    private val controller = ShellController(PhoneUiState<String>(locked = false), {}, {}, {})

    private fun active(episode: EpisodePack = fixture.episode): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.title, episode, clock, dispatcher = worker)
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

    private fun pinnedEpisode(): EpisodePack {
        val tool =
            InteractionDef(Presentation.TOOL, "finder", Resolution.COMMIT, "Pick", null, listOf(OptionDef("Continue")))
        return EpisodePack(fixture.episode.header, incoming + Op.Ask(FIRST) + Op.Lock("End", true), listOf(tool))
    }

    @Test
    fun savingAMessageWhilePinnedRefreshesOnlyTheReopenedSheet() {
        active(pinnedEpisode()).use { time ->
            val actor = time.director
            val original = actor.state.value
            val prompt = assertNotNull(original.interaction)
            val request = SurfaceRequest("sheet", prompt, SurfaceStyle.Sheet, required = true, canPin = true)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val sheet = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            sheet.present()
            sheet.pin(true)
            assertNull(controller.state.modal)
            var pins = NO_PINS
            val watch = time.observe(mount.host.session.pins) { pins = it.saved.size }
            val seq =
                original.view
                    .items(chat)
                    .single()
                    .seq
            val save = Input.SavePin(chat.id, seq)
            mount.host.intent(Intent.Play(save))
            time.advanceUntilIdle()
            watch.cancel()
            assertEquals(ONE_PIN, pins)
            val saved = actor.state.value.view
            assertNotSame(original.view, saved)
            assertEquals(prompt, actor.state.value.interaction)
            sheet.choose(FIRST)
            time.advanceUntilIdle()
            assertSame(saved, actor.state.value.view)
            sheet.pin(false)
            assertNotNull(controller.state.modal)
            sheet.choose(FIRST)
            sheet.choose(FIRST)
            time.advanceUntilIdle()
            assertNull(actor.state.value.interaction)
            assertEquals(SessionStatus.EPISODE_ENDED, actor.state.value.status)
            assertNull(controller.state.overlay)
            mount.host.close()
        }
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
        const val NO_PINS = 0
        const val ONE_PIN = 1
        const val FIRST = 0
        const val START = 0L
    }
}
