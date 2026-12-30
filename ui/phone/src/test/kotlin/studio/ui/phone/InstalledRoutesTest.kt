package studio.ui.phone

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.session.ScrollAnchor
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.InstalledRoutes
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.route
import studio.ui.phone.shell.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val PLAYBACK = 1L
private const val FIRST = 0

internal class InstalledRoutesTest {
    private val app = AppId("inbox")
    private val other = AppId("archive")
    private val id = ThreadId("friend")
    private val routes = InstalledRoutes(setOf(app, other), mapOf(id to app))
    private val home = PhoneUiState<AppRoute>(locked = false)

    @Test
    fun restoresTheOriginalBackDestinationForOrdinaryAndDirectLinks() {
        val list = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app)))
        val thread = PhoneReducer.reduce(list, PhoneAction.Push(AppRoute(app, id)))
        val direct = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app, id)))
        for (screen in listOf(home, list, thread, direct)) {
            val route = screen.snapshot().route(PLAYBACK)
            val saved = ViewState(route = route.route, openThread = route.thread)
            val restored = routes.restore(saved, locked = false)
            assertEquals(screen, restored)
            assertEquals(screen.copy(locked = true), routes.restore(saved, locked = true))
        }
        assertEquals(PhoneRoute.App(app, AppRoute(app, id)), routes.destination(OpContext.InThread(id)))
    }

    @Test
    fun recoveryKeepsAnUnsentLineInItsThreadWithoutBypassingALock() {
        val pending = OpContext.InThread(id)
        val direct = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app, id)))
        assertEquals(direct, routes.restore(ViewState(), false, pending))
        assertEquals(home.copy(locked = true), routes.restore(ViewState(), true, pending))
        assertEquals(home, routes.restore(ViewState(), false, OpContext.InThread(ThreadId("absent"))))
    }

    @Test
    fun noticeTargetsOnlyRevealedUnreadMessagesAndTheJumpDoesNotSurviveRestore() {
        val context = NoticePlayback.chat
        val installed = InstalledRoutes(setOf(app), mapOf(context.id to app))
        val line = Op.Say(NoticePlayback.sender, Body.Text("Notice"))
        NoticePlayback(listOf(Op.Enter(context), line, line)).use { playback ->
            val state = SessionState(playback.view, playback.state, SessionStatus.PLAYING)
            val first =
                playback.view
                    .items(context)
                    .first()
                    .seq
            val last =
                playback.view
                    .items(context)
                    .last()
                    .seq
            val anchor = ViewState(scroll = persistentMapOf(context.id to ScrollAnchor(first, FIRST)))
            val second = state.copy(readThrough = persistentMapOf(context.id to first), viewState = anchor)
            val read = state.copy(readThrough = persistentMapOf(context.id to last))
            assertEquals(first.toLong(), installed.destination(context, state)?.route?.at)
            val jump = AppRoute(app, context.id, last.toLong())
            assertEquals(jump, installed.destination(context, second)?.route)
            val waiting = AppRoute(app, context.id, openedFromNotice = true)
            assertEquals(waiting, installed.destination(context, read)?.route)
            assertNull(installed.destination(NoticePlayback.group, state))
            for (route in listOf(jump, waiting)) {
                val opened = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, route))
                val saved = opened.snapshot().route(PLAYBACK)
                val restored = installed.restore(ViewState(route = saved.route, openThread = saved.thread), false)
                assertEquals(PhoneRoute.App(app, AppRoute(app, context.id)), restored.stack.last())
            }
        }
    }

    @Test
    fun onlyANoticeMarksThePlaceBeforeItsFirstLineIsRevealed() {
        val context = NoticePlayback.chat
        val installed = InstalledRoutes(setOf(app), mapOf(context.id to app))
        NoticePlayback(listOf(Op.Enter(context), Op.Ask(FIRST)), follow = true).use { playback ->
            val frame = SessionState(playback.view, playback.state, SessionStatus.PLAYING)
            val ordinary = AppRoute(app, context.id)
            assertEquals(ordinary.copy(openedFromNotice = true), installed.destination(context, frame)?.route)
            assertEquals(ordinary, installed.destination(context)?.route)
            val inApp = OpContext.InApp(app)
            assertEquals(AppRoute(app, openedFromNotice = true), installed.destination(inApp, frame)?.route)
            assertEquals(AppRoute(app), installed.destination(inApp)?.route)
        }
    }

    @Test
    fun staleTitleDataIsNeverRoutedToTheWrongPlugin() {
        val absent = ThreadId("removed")
        assertNull(routes.destination(OpContext.InThread(absent)))
        assertNull(routes.destination(OpContext.InApp(AppId("disabled"))))
        assertEquals(home, routes.restore(ViewState(route = "app/removed"), false))
        assertEquals(home, routes.restore(ViewState(route = "app/archive", openThread = id), false))
        assertEquals(home, routes.restore(ViewState(route = "direct/inbox", openThread = absent), false))
    }
}
