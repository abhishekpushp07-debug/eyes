package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.ui.phone.shell.BackTarget
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneAction.Back
import studio.ui.phone.shell.PhoneAction.Home
import studio.ui.phone.shell.PhoneAction.Lock
import studio.ui.phone.shell.PhoneAction.Unlock
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Fixture sizes and the random seed are part of the test vector.
@Suppress("MagicNumber")
internal class PhoneReducerTest {
    private val app = AppId("first")
    private val other = AppId("second")
    private val open = PhoneAction.OpenApp(app, "root")
    private val swap = PhoneAction.OpenApp(other, "root")
    private val push = PhoneAction.Push("detail")
    private val show = PhoneAction.ShowOverlay(Overlay("prompt", required = false, coversContext = true))
    private val required = PhoneAction.ShowOverlay(show.overlay.copy(required = true))
    private val hide = PhoneAction.HideOverlay("prompt")
    private val enter = PhoneAction.EnterScene(PlaceId("outside"))
    private val leave = PhoneAction.LeaveScene
    private val home = listOf(PhoneRoute.Home)
    private val root = home + PhoneRoute.App(app, "root")
    private val nested = root + PhoneRoute.App(app, "detail")
    private val second = home + PhoneRoute.App(other, "root")

    @Test
    fun navigationTable() {
        val cases =
            listOf(
                listOf(open) to home,
                listOf(Unlock, Back) to home,
                listOf(Unlock, open) to root,
                listOf(Unlock, push) to home,
                listOf(Unlock, open, push) to nested,
                listOf(Unlock, open, push, push) to nested,
                listOf(Unlock, open, push, Back) to root,
                listOf(Unlock, open, Back) to home,
                listOf(Unlock, open, push, Home) to home,
                listOf(Unlock, open, push, swap) to second,
                listOf(Unlock, open, push, swap, Back) to home,
                listOf(Unlock, open, Lock, Home) to root,
                listOf(Unlock, open, Lock, Unlock, push) to nested,
                listOf(Unlock, open, show, Back) to root,
                listOf(Unlock, open, show, Back, Back) to home,
                listOf(Unlock, open, required, Back, Back) to root,
                listOf(Unlock, open, required, hide, Back) to home,
                listOf(Unlock, open, enter, Home) to root,
                listOf(Unlock, open, enter, leave, Back) to home,
                listOf(Unlock, open, required, PhoneAction.HideOverlay("stale"), Home) to root,
            )
        assertEquals(20, cases.size)
        cases.forEach { (actions, expected) ->
            assertEquals(expected, actions.fold(PhoneUiState<String>(), PhoneReducer::reduce).stack, actions.toString())
        }
        assertEquals(BackTarget.LeaveTitle, PhoneReducer.backTarget(PhoneUiState<String>(locked = false)))
    }

    @Test
    fun arbitraryActionsKeepExactlyOneRootAndOneApp() {
        val random = Random(1401)
        val actions = listOf(open, swap, push, Back, Home, Lock, Unlock, show, hide, required, enter, leave)
        var state = PhoneUiState<String>()
        repeat(10_000) {
            val action = actions.random(random)
            val next = PhoneReducer.reduce(state, action)
            assertEquals(next, PhoneReducer.reduce(state, action))
            assertEquals(PhoneRoute.Home, next.stack.first())
            val apps = next.stack.drop(1).filterIsInstance<PhoneRoute.App<String>>()
            assertEquals(next.stack.size - 1, apps.size)
            assertTrue(apps.all { it.app == apps.first().app })
            state = next
        }
    }
}
