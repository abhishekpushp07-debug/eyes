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
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.forScene
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.sessionSurface
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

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
            val actor = time.director
            actor.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            // FREE playback can already be requesting a reply alongside the incoming message.
            actor.intent(
                Intent.Unlock(
                    actor.state.value.director.notices
                        .single { it.seq != null },
                ),
            )
            time.advanceUntilIdle()
            actor.intent(Intent.Focus(null))
            time.advanceUntilIdle()
        }

    private fun pinnedEpisode(kind: String = "finder"): EpisodePack {
        val tool =
            InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Pick", null, listOf(OptionDef("Continue")))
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

    /** The sheet stands open, and the list of his pins, or a paper of last week, makes another picture of the story. */
    @Test
    fun whatHeChoosesOnAnOpenSheetCountsWhateverTheStoryPublished() {
        for (tool in listOf("night", "envelope")) {
            active(pinnedEpisode(tool)).use { time ->
                val actor = time.director
                val before = actor.state.value
                val prompt = assertNotNull(before.interaction)
                val request = SurfaceRequest(tool, prompt, SurfaceStyle.Full, required = true, canPin = false)
                val mount = controller.mount(actor, fixture.title, routes, Unit, {})
                val sheet = assertNotNull(mount.sessionSurface(actor, request, time.scope))
                sheet.present()
                val line = before.view.items(chat).single()
                actor.intent(Intent.Play(Input.SavePin(chat.id, line.seq)))
                time.advanceUntilIdle()
                assertNotSame(before.view, actor.state.value.view)
                sheet.choose(FIRST)
                time.advanceUntilIdle()
                assertNull(actor.state.value.interaction, "$tool: his finger was not heard")
                assertNull(controller.state.overlay)
                mount.host.close()
            }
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

    @Test
    fun aWanderedCardReturnsToTheThreadBeforeItsConsequenceIsRevealed() {
        val consequence = Op.Say(sender, Body.Text("At the door"))
        val answer = OptionDef("Show", outcome = listOf(consequence))
        val card = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Where?", null, listOf(answer))
        val ops = incoming + Op.Ask(FIRST) + Op.Ask(FIRST.inc()) + Op.Lock("Final", true)
        val episode = EpisodePack(fixture.episode.header, ops, listOf(card, fixture.episode.interactions.single()))
        val expected = PhoneRoute.App(app, "direct")
        val mounted =
            PluginRoutes<String, Unit>({ context -> expected.takeIf { context == chat } }, { _, _ -> chat.id }, {})
        active(episode).use { time ->
            val actor = time.director
            val frame = actor.state.value
            assertNull(frame.director.focus)
            assertEquals(chat, frame.decisionContext)
            val prompt = assertNotNull(frame.interaction)
            val request = SurfaceRequest("card", prompt, SurfaceStyle.Sheet, required = true, canPin = false)
            val mount = controller.mount(actor, fixture.title, mounted, Unit, {})
            val sheet = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            var observed = false
            time.observe(actor.state) { published ->
                if (!observed && (published.view.items(chat).lastOrNull() as? Item.Bubble)?.body == consequence.body) {
                    assertEquals(expected, controller.state.current)
                    assertNull(controller.state.overlay)
                    assertEquals(chat, published.director.focus)
                    observed = true
                }
            }
            sheet.present()
            sheet.choose(FIRST)
            time.advanceUntilIdle()
            assertEquals(true, observed)
            assertEquals(expected, controller.state.current)
            assertNull(controller.state.overlay)
            val next = actor.state.value
            assertEquals(chat, next.director.focus)
            assertEquals(FIRST.inc(), next.interaction?.index)
            assertEquals(consequence.body, (next.view.items(chat).last() as Item.Bubble).body)
            mount.host.close()
        }
    }

    @Test
    fun sceneCardsKeepTheContextWithoutChangingOrdinarySheetsOrSystemDialogs() {
        active().use { time ->
            val prompt = assertNotNull(time.director.state.value.interaction)
            val sheet = PluginRequest("card", prompt.copy(present = Presentation.CARD))
            val dialog = PluginRequest("dialog", prompt)
            assertSame(sheet, sheet.forScene(false))
            assertSame(sheet, sheet.forScene(true))
            val full = sheet.copy(style = SurfaceStyle.Full)
            assertSame(full, full.forScene(false))
            val overScene = full.forScene(true)
            assertEquals(SurfaceStyle.Sheet, overScene.style)
            assertSame(sheet.interaction, overScene.interaction)
            assertSame(dialog, dialog.forScene(true))
        }
    }

    @Test
    fun listDelayFollowsTheQuestionAcrossFocusChangesAndExpiresOnRestart() {
        active(delayedQuestion(fixture.episode, chat.id)).use { time ->
            checkDelayBoundary(time, RevealedChoice(time.director))
        }
    }

    @Test
    fun onlyTheMountedSheetMayConfirmARevealedSearchResult() {
        val target = Target.Message(chat.id, "Incoming")
        val answer = OptionDef("Shown", targets = listOf(target))
        val question = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(answer))
        val episode = EpisodePack(fixture.episode.header, fixture.episode.ops, listOf(question))
        active(episode).use { time ->
            val actor = time.director
            val prompt = assertNotNull(actor.state.value.interaction)
            check(prompt.options.isEmpty())
            val request = SurfaceRequest("card", prompt, SurfaceStyle.Sheet, required = false, canPin = true)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val choices = RevealedChoice(actor)
            val stale = assertNotNull(mount.sessionSurface(actor, request, time.scope, choices))
            stale.present()
            val live = assertNotNull(mount.sessionSurface(actor, request, time.scope, choices))
            live.present()
            stale.choose(FIRST)
            assertEquals(FIRST, choices.count)
            live.choose(FIRST)
            live.choose(FIRST)
            time.advanceUntilIdle()
            assertEquals(FIRST.inc(), choices.count)
            assertNull(controller.state.modal)
            assertEquals(SessionStatus.EPISODE_ENDED, actor.state.value.status)
            mount.host.close()
        }
    }

    private companion object {
        const val NO_PINS = 0
        const val ONE_PIN = 1
        const val FIRST = 0
    }
}
