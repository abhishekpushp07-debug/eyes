package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SavedPhone
import studio.ui.phone.shell.restore
import studio.ui.phone.shell.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ShellRestoreTest {
    @Test
    fun restoresValidatedStackAndDiscardsTransientPresentation() {
        val home = PhoneUiState<String>(locked = false)
        val app = PhoneReducer.reduce(home, PhoneAction.OpenApp(AppId("inbox"), "main"))
        val thread = PhoneReducer.reduce(app, PhoneAction.Push("thread"))
        val snapshot = thread.copy(scene = PlaceId("outside")).snapshot()
        assertEquals(thread, snapshot.restore { _, _ -> true })
        assertEquals(home, snapshot.restore { _, route -> route != "thread" })
        assertEquals(home, snapshot.copy(routes = emptyList()).restore { _, _ -> true })
        val mixed = snapshot.routes + PhoneRoute.App(AppId("notes"), "item")
        assertEquals(home.copy(locked = true), SavedPhone(true, mixed).restore { _, _ -> true })
    }
}
