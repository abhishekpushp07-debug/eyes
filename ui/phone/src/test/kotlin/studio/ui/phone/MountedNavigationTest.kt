package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.shell.BackHandling
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneMount
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.SavedPhone
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.restore
import studio.ui.phone.shell.sessionShell
import studio.ui.phone.shell.shadePanel
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame

private typealias MountedPhone = PhoneMount<String, Unit, Unit>

// Exact viewport dimensions and checkpoint counts are fixture inputs.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
internal class MountedNavigationTest {
    @Test
    fun routesAndFocusMoveWithoutAdvancingTheDisplayedWorld() {
        val observations = mutableListOf<SessionState>()
        NavigationWalk().play { observations.add(it.state.value) }
        assertEquals(15, observations.size)
        val first = observations.first()
        observations.forEach {
            assertEquals(first.committedInputs, it.committedInputs)
            assertSame(first.view, it.view)
            assertEquals(first.playback, it.playback)
            assertEquals(first.readThrough, it.readThrough)
        }
    }
}

/** Reuse the same walk with a test-only engine observer to check the journal and world digest. */
@Suppress("MagicNumber")
internal class NavigationWalk {
    private val other = AppId("messages")
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Notice"))), follow = false)
    private val routes =
        PluginRoutes<String, Unit>(
            { if (it == chat) PhoneRoute.App(app, DETAIL) else null },
            { id, route -> chat.id.takeIf { id == app && route == DETAIL } },
            {},
        )
    private var saved: SavedPhone<String>? = null
    private var pulses = 0
    private lateinit var phone: MountedPhone
    private lateinit var time: VirtualDirector<TitleSession, SessionState>
    private val session get() = time.director
    private lateinit var inspect: (TitleSession) -> Unit

    fun play(observer: (TitleSession) -> Unit) {
        inspect = observer
        time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, program.title, program.episode, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            time.advance(0L)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            time.advanceUntilIdle()
            withShell({ screen(PhoneUiState(locked = false)) }) { view ->
                walk(view)
                cover(view)
            }
            val record = assertNotNull(saved)
            val restored = record.restore { id, route -> id == app && route in setOf(LIST, DETAIL) }
            withShell({ screen(restored) }) { view ->
                assertEquals(listOf(DETAIL), view.shellText())
                view.checkpoint(DETAIL, chat)
                phone.host.nav.back()
                view.checkpoint(LIST, OpContext.InApp(app))
            }
            val invalid = record.restore { _, route -> route != DETAIL }
            withShell({ screen(invalid) }) { view ->
                assertFalse(DETAIL in view.shellText())
                view.checkpoint(null, null)
            }
        }
    }

    private fun walk(view: ComposeView) {
        view.checkpoint(null, null)
        view.tapShell(OTHER)
        view.checkpoint(OTHER, OpContext.InApp(other))
        phone.host.nav.back()
        view.checkpoint(null, null)
        view.tapShell(SHADE)
        view.checkpoint(null, null)
        view.tapShell("Notice")
        view.checkpoint(DETAIL, chat)
        phone.host.nav.home()
        view.checkpoint(null, null)
        view.tapShell(LIST)
        view.checkpoint(LIST, OpContext.InApp(app))
        view.tapShell(LIST)
        view.checkpoint(DETAIL, chat)
    }

    private fun cover(view: ComposeView) {
        val controller = phone.controller
        val start = controller.state
        val back = BackHandling(start)
        back.cancel()
        back.commit(start, controller::back)
        assertSame(start, controller.state)
        view.resizeShell(915, 412)
        view.checkpoint(DETAIL, chat)
        controller.dispatch(PhoneAction.ShowOverlay(fixtureQuestion))
        view.checkpoint(DETAIL, null)
        phone.host.nav.back()
        view.resizeShell(820, 900)
        assertEquals(1, pulses)
        assertEquals(listOf("Choose"), view.shellText())
        view.checkpoint(DETAIL, null)
        view.tapShell("Choose")
        view.checkpoint(DETAIL, chat)
    }

    private fun ComposeView.checkpoint(
        route: String?,
        focus: Ctx?,
    ) {
        settleShell()
        time.advance(0L)
        settleShell()
        time.advance(0L)
        val current = phone.controller.state.current
        if (route == null) {
            assertEquals<PhoneRoute<String>>(PhoneRoute.Home, current)
        } else {
            val expected = if (route == OTHER) other else app
            assertEquals<PhoneRoute<String>>(PhoneRoute.App(expected, route), current)
        }
        assertEquals(focus, session.state.value.director.focus)
        inspect(session)
    }

    @Composable
    private fun screen(initial: PhoneUiState<String>) {
        sessionShell(PhoneSession(session), {
            val controller = ShellController(initial, {}, { pulses++ }) { saved = it }
            controller.mount(session, program.title, routes, Unit, {}).also { phone = it }
        }, { 1f }) { owner ->
            val nav = owner.host.nav
            val send = owner.controller::dispatch
            ShellSlots(
                lock = { error("Unexpected lock") },
                home = {
                    Column {
                        BasicText(LIST, Modifier.clickable { nav.open(app, LIST) })
                        BasicText(OTHER, Modifier.clickable { nav.open(other, OTHER) })
                        BasicText(SHADE, Modifier.clickable { send(PhoneAction.ShowOverlay(shade)) })
                    }
                },
                app = { BasicText(it.route, Modifier.clickable { nav.push(DETAIL) }) },
                scene = { error("Unexpected scene") },
                overlay = { sheet ->
                    if (sheet == shade) {
                        noticePanel(owner)
                    } else {
                        BasicText(sheet.key, Modifier.clickable { send(PhoneAction.HideOverlay(sheet.key)) })
                    }
                },
            )
        }
    }

    @Composable
    private fun noticePanel(owner: MountedPhone) {
        val notice =
            session.state.value.director.notices
                .single()
        val data = ShadeContent("Today", "Empty", listOf(listOf(notice)), Color.White, TextStyle.Default)
        shadePanel({ data }, { 1f }, { 1L }, {
            owner.controller.dispatch(PhoneAction.HideOverlay(SHADE))
            owner.navigation.open(it.context)
        }) { BasicText(it.preview) }
    }

    private companion object {
        const val LIST = "Conversations"
        const val DETAIL = "Thread"
        const val OTHER = "Messages"
        const val SHADE = "Notifications"
        val shade = fixtureQuestion.copy(key = SHADE, required = false)
    }
}
