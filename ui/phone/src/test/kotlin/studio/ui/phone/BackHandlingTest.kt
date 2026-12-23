package studio.ui.phone

import studio.kernel.AppId
import studio.ui.phone.shell.BackHandling
import studio.ui.phone.shell.BackTarget
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class BackHandlingTest {
    private var state = PhoneUiState<String>(locked = false)
    private val results = mutableListOf<BackTarget>()
    private val navigator =
        ShellNavigator<String, Overlay>(
            ::dispatch,
            { BackHandling(state).commit(state, ::perform) },
            { dispatch(PhoneAction.ShowOverlay(it)) },
        )

    private fun dispatch(action: PhoneAction<String>) {
        state = PhoneReducer.reduce(state, action)
    }

    private fun perform(target: BackTarget) {
        results.add(target)
        dispatch(PhoneAction.Back)
    }

    @Test
    fun overlayBeforeDetailBeforeRootBeforeHub() {
        val app = AppId("alpha")
        navigator.open(app, "root")
        navigator.push("detail")
        navigator.showSurface(Overlay("sheet", required = false, coversContext = true))
        navigator.back()
        assertNull(state.overlay)
        assertEquals(PhoneRoute.App(app, "detail"), state.current)
        navigator.back()
        assertEquals(PhoneRoute.App(app, "root"), state.current)
        navigator.back()
        assertEquals(PhoneRoute.Home, state.current)
        navigator.back()
        assertEquals(listOf(BackTarget.DismissOverlay, BackTarget.Pop, BackTarget.Pop, BackTarget.LeaveTitle), results)
    }

    @Test
    fun cancelAndStaleGestureCannotPopTheNewScreen() {
        navigator.open(AppId("alpha"), "root")
        val start = state
        val drag = BackHandling(state)
        assertEquals(PhoneRoute.Home, drag.destination.current)
        drag.cancel()
        drag.commit(state, ::perform)
        assertSame(start, state)
        val stale = BackHandling(state)
        navigator.push("new")
        stale.commit(state, ::perform)
        assertEquals(emptyList(), results)
        navigator.home()
        assertEquals(PhoneRoute.Home, state.current)
    }

    @Test
    fun requiredDialogPulsesOnceEvenOnDoubleDelivery() {
        navigator.showSurface(Overlay("ask", required = true, coversContext = true))
        val initial = state
        val gesture = BackHandling(state)
        gesture.commit(state, ::perform)
        gesture.commit(state, ::perform)
        assertSame(initial, state)
        assertEquals(listOf(BackTarget.Pulse), results)
    }
}
