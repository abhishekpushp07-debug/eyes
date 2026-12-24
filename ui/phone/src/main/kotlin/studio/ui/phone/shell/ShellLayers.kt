package studio.ui.phone.shell

import android.os.Trace
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import studio.engine.session.SessionState
import studio.kernel.PlaceId
import studio.ui.phone.scene.withDirector

internal class ShellSlots<R>(
    val lock: @Composable () -> Unit,
    val home: @Composable () -> Unit,
    val app: @Composable (PhoneRoute.App<R>) -> Unit,
    val scene: @Composable (PlaceId) -> Unit,
    val overlay: @Composable (Overlay) -> Unit,
)

private const val REST = 0f
private const val NORMAL = 1f
private const val BACK_SHRINK = 0.08f

/** State changes only on commit. The drag updates a layer on top of the real destination. */
@Composable
internal fun <R> shellLayers(
    state: PhoneUiState<R>,
    slots: ShellSlots<R>,
    commit: (BackTarget) -> Unit,
) {
    var behind by remember { mutableStateOf<PhoneUiState<R>?>(null) }
    val drag = remember { mutableFloatStateOf(REST) }
    shellBackHandler(state, { behind = it }, { drag.floatValue = it }, commit)
    Box(Modifier.fillMaxSize().clipToBounds()) {
        behind?.let { shellPage(it, slots) }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val scale = NORMAL - drag.floatValue * BACK_SHRINK
                scaleX = scale
                scaleY = scale
            },
        ) {
            shellPage(state, slots)
        }
    }
}

@Composable
private fun <R> shellPage(
    state: PhoneUiState<R>,
    slots: ShellSlots<R>,
) {
    if (state.locked) {
        slots.lock()
        return
    }
    if (state.modal?.coversContext != true) {
        val current = state.current
        when {
            state.scene != null -> slots.scene(state.scene)
            current is PhoneRoute.App -> slots.app(current)
            else -> slots.home()
        }
    }
    state.overlay?.let { slots.overlay(it) }
}

internal class ShellController<R>(
    initial: PhoneUiState<R>,
    private val leaveTitle: () -> Unit,
    private val pulse: () -> Unit,
    private val changed: (SavedPhone<R>) -> Unit,
) {
    var state by mutableStateOf(initial)
        private set

    fun back(target: BackTarget = PhoneReducer.backTarget(state)) {
        if (target != PhoneReducer.backTarget(state)) return
        when (target) {
            BackTarget.LeaveTitle -> leaveTitle()
            BackTarget.Pulse -> pulse()
            BackTarget.Blocked -> Unit
            BackTarget.Pop, BackTarget.DismissOverlay -> applyAction(PhoneAction.Back)
        }
    }

    fun dispatch(action: PhoneAction<R>) {
        if (action == PhoneAction.Back) back() else applyAction(action)
    }

    fun synchronize(frame: SessionState) = commit(state.withDirector(frame))

    private fun commit(next: PhoneUiState<R>) {
        val previous = state
        if (previous === next) return
        state = next
        if (next.locked != previous.locked || next.stack != previous.stack) changed(next.snapshot())
    }

    private fun applyAction(action: PhoneAction<R>) {
        Trace.beginSection("studio.shell.reduce")
        try {
            commit(PhoneReducer.reduce(state, action))
        } finally {
            Trace.endSection()
        }
    }
}
