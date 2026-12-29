package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.Watch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneRoute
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

/** The question is asked in one conversation. The sheet that answers it lies over the whole phone. */
@Suppress("MagicNumber") // One question, so its number is the first.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelRouteTest {
    private val before = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Where is it?")))
    private val fixture = NoticeProgram(before, follow = false)
    private val ways = listOf(Target.Thread(chat.id), Target.Thread(sms.id), ContactTarget(sender))
    private val controller = ShellController(PhoneUiState<String>(locked = false), {}, {}, {})
    private val routes =
        PluginRoutes<String, Unit>(
            { context -> (context as? OpContext.InThread)?.let { PhoneRoute.App(app, it.id.value) } },
            { _, route -> ThreadId(route) },
            {},
        )

    private fun episode(tool: String): EpisodePack {
        val options =
            ways.mapIndexed {
                index,
                way,
                ->
                OptionDef("Way", targets = listOf(way), flags = listOf(FlagId("WAY$index")))
            }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Tell her", null, options)
        return EpisodePack(
            fixture.episode.header,
            before + Op.Ask(0) + Op.Say(sender, Body.Text("Thanks")) + Op.Lock("End", true),
            listOf(question),
            direction = mapOf(ChannelWords.TABLE.run { name to encode(ChannelWords(mapOf(0 to "Under the stone."))) }),
        )
    }

    /** Where the phone stands after [way] was taken on the sheet. */
    private fun after(
        way: Target,
        tool: String = "channel",
    ): PhoneRoute<String>? =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.title, episode(tool), clock, dispatcher = worker)
            },
            { it.state },
        ).use { time: VirtualDirector<TitleSession, SessionState> ->
            val actor = time.director
            actor.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            val notices = actor.state.value.director.notices
            actor.intent(Intent.Unlock(notices.last()))
            time.advanceUntilIdle()
            val prompt = assertNotNull(actor.state.value.interaction)
            assertEquals(tool == "channel", Watch.channel(actor.state.value) != null)
            val mount = controller.mount(actor, fixture.title, routes, Unit, {})
            val request = SurfaceRequest("0", prompt, SurfaceStyle.Full, required = false, canPin = true)
            val sheet = assertNotNull(mount.sessionSurface(actor, request, time.scope))
            sheet.present()
            sheet.submit(way)
            time.advanceUntilIdle()
            assertNull(controller.state.overlay)
            mount.host.close()
            controller.state.current
        }

    @Test
    fun aMessageIsFollowedIntoTheConversationItWasSentTo() {
        assertEquals(PhoneRoute.App(app, sms.id.value), after(Target.Thread(sms.id)))
    }

    @Test
    fun whoTellsItInPersonStaysWhereHeWasAsked() {
        assertEquals(PhoneRoute.App(app, chat.id.value), after(ContactTarget(sender)))
    }

    @Test
    fun everyOtherToolLeadsBackToItsQuestion() {
        assertEquals(PhoneRoute.App(app, chat.id.value), after(Target.Thread(sms.id), tool = "finder"))
    }
}
