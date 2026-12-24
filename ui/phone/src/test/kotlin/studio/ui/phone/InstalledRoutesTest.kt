package studio.ui.phone

import studio.engine.session.ViewState
import studio.kernel.AppId
import studio.kernel.ThreadId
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
    fun staleTitleDataIsNeverRoutedToTheWrongPlugin() {
        val absent = ThreadId("removed")
        assertNull(routes.destination(OpContext.InThread(absent)))
        assertNull(routes.destination(OpContext.InApp(AppId("disabled"))))
        assertEquals(home, routes.restore(ViewState(route = "app/removed"), false))
        assertEquals(home, routes.restore(ViewState(route = "app/archive", openThread = id), false))
        assertEquals(home, routes.restore(ViewState(route = "direct/inbox", openThread = absent), false))
    }
}
