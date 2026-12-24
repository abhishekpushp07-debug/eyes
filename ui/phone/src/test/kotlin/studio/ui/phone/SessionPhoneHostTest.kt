package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellNavigator
import studio.ui.phone.shell.bindNavigation
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private typealias PluginHost = PhoneHost<Selectors, TitlePack, Intent, ThreadId, String, Unit>

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionPhoneHostTest {
    private val actions = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Incoming")))
    private val fixture = NoticeProgram(actions, follow = true)
    private val cues = mutableListOf<String>()
    private val surfaces = mutableListOf<String>()
    private val controller = ShellController(PhoneUiState<ThreadId>(), {}, {}, {})
    private val nav = ShellNavigator<ThreadId, String>(controller::dispatch, { controller.back() }, surfaces::add)

    private fun play() =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.title, fixture.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun pluginReadsTheLiveSelectorAndDetachedControlsCannotReachAReplay() {
        play().use { time ->
            time.advance(START)
            val session = time.director
            val host = SessionPhoneHost(session, fixture.title, nav, Unit, cues::add)
            withShell({ mountedPlugin(host) }) {
                time.advance(START)
                assertEquals(Pace.FAST, session.state.value.director.pace)
                assertEquals(listOf("Image"), cues)
                assertEquals(listOf("details"), surfaces)
                routes.open(OpContext.InApp(app))
                view.settleShell()
                assertEquals(PhoneRoute.Home, controller.state.current)
                session.intent(Intent.StartEpisode(fixture.episode.header.episode))
                time.advance(START)
                host.intent(Intent.SetPace(Pace.INSTANT))
                host.nav.showSurface("old")
                host.cue("old")
                time.advance(START)
                assertEquals(Pace.NORMAL, session.state.value.director.pace)
                assertEquals(listOf("Image"), cues)
                assertEquals(listOf("details"), surfaces)
            }
            host.close()
        }
    }

    @Test
    fun aLockTapOpensTheAddressedAppOnlyAfterTheSessionUnlocks() {
        play().use { time ->
            val session = time.director
            val notices = SessionNotices(session, fixture.title, time.clock, time.scope)
            time.advance(fixture.title.manifest.pacing.bubbleGapMs)
            val routes =
                SessionNavigation(controller, session) { ctx ->
                    (ctx as? OpContext.InThread)?.let { PhoneRoute.App(app, it.id) }
                }
            withShell({ bindNavigation(session, controller, routes, { _, row -> row }, { OPEN }) }) { view ->
                val frame = notices.state.value
                val notice =
                    frame.center.lockStack
                        .single()
                        .newest
                notices.tap(frame.playback, notice.context, routes::open)
                assertTrue(controller.state.locked)
                time.advance(START)
                view.settleShell()
                time.advance(START)
                assertFalse(controller.state.locked)
                assertEquals(PhoneRoute.App(app, chat.id), controller.state.current)
                assertEquals(chat, session.state.value.director.focus)
                assertTrue(
                    session.state.value.readThrough
                        .isEmpty(),
                )
                routes.open(OpContext.InApp(app))
                view.settleShell()
                assertEquals(PhoneRoute.Home, controller.state.current)
                session.intent(Intent.StartEpisode(fixture.episode.header.episode))
                time.advance(START)
                view.settleShell()
                assertTrue(controller.state.locked)
            }
        }
    }

    private companion object {
        const val START = 0L
        const val OPEN = 1f
    }
}

@Composable
private fun mountedPlugin(host: PluginHost) {
    LaunchedEffect(host) {
        if (host.session.lock
                .first()
                .locked
        ) {
            host.intent(Intent.SetPace(Pace.FAST))
            host.cue(host.lex.text(LexKeys.NOTICE_PHOTO))
            host.nav.showSurface("details")
        }
    }
}
