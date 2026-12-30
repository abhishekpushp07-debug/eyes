package studio.ui.phone.shell

import kotlinx.collections.immutable.persistentListOf
import studio.ui.phone.shell.PhoneAction.Back
import studio.ui.phone.shell.PhoneAction.EnterScene
import studio.ui.phone.shell.PhoneAction.HideOverlay
import studio.ui.phone.shell.PhoneAction.Home
import studio.ui.phone.shell.PhoneAction.LeaveScene
import studio.ui.phone.shell.PhoneAction.Lock
import studio.ui.phone.shell.PhoneAction.OpenApp
import studio.ui.phone.shell.PhoneAction.Push
import studio.ui.phone.shell.PhoneAction.ShowOverlay
import studio.ui.phone.shell.PhoneAction.StepOut
import studio.ui.phone.shell.PhoneAction.Unlock

internal object PhoneReducer {
    private const val ROOT_DEPTH = 1

    /** The host handles effects only on commit, never during the gesture preview. */
    fun backTarget(state: PhoneUiState<*>): BackTarget =
        when {
            state.locked -> BackTarget.LeaveTitle
            state.modal?.required == true -> BackTarget.Pulse
            state.modal != null -> BackTarget.DismissOverlay
            state.scene != null -> BackTarget.Blocked
            state.stack.size > ROOT_DEPTH -> BackTarget.Pop
            else -> BackTarget.LeaveTitle
        }

    fun <R> reduce(
        state: PhoneUiState<R>,
        action: PhoneAction<R>,
    ): PhoneUiState<R> =
        when (action) {
            Lock -> state.copy(locked = true)
            Unlock -> state.copy(locked = false)
            Back -> back(state)
            is ShowOverlay -> display(state, action.overlay)
            is HideOverlay -> if (action.matches(state.overlay)) state.copy(overlay = null) else state
            is EnterScene -> state.copy(scene = action.place)
            LeaveScene -> state.copy(scene = null)
            is StepOut -> state.copy(scene = state.scene.takeUnless { action.away }, away = action.away)
            is OpenApp, is Push, Home -> navigate(state, action)
        }

    private fun <R> display(
        state: PhoneUiState<R>,
        next: Overlay,
    ): PhoneUiState<R> {
        val previous = state.overlay
        if (previous?.required == true && previous.key != next.key) return state
        return state.copy(overlay = next)
    }

    private fun <R> navigate(
        state: PhoneUiState<R>,
        action: PhoneAction<R>,
    ): PhoneUiState<R> {
        if (state.locked || state.scene != null || state.modal != null) return state
        val stack =
            when (action) {
                Home -> {
                    persistentListOf(PhoneRoute.Home)
                }

                is OpenApp -> {
                    persistentListOf(PhoneRoute.Home, PhoneRoute.App(action.app, action.route))
                }

                is Push -> {
                    val top = state.current as? PhoneRoute.App ?: return state
                    if (top.route == action.route) return state
                    state.stack.adding(PhoneRoute.App(top.app, action.route))
                }

                else -> {
                    return state
                }
            }
        return state.copy(stack = stack)
    }

    private fun <R> back(state: PhoneUiState<R>): PhoneUiState<R> =
        when (backTarget(state)) {
            BackTarget.Pop -> state.copy(stack = state.stack.removingAt(state.stack.lastIndex))
            BackTarget.DismissOverlay -> state.copy(overlay = null)
            BackTarget.LeaveTitle, BackTarget.Pulse, BackTarget.Blocked -> state
        }
}
