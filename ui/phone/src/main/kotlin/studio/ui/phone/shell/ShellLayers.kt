package studio.ui.phone.shell

import android.os.Trace
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.ui.kit.layout.PhoneFrame
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.glass.UnderCall
import studio.ui.phone.scene.withDirector

@Composable
internal fun storyFrame(
    backdrop: @Composable () -> Unit,
    underlay: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    PhoneFrame(wallpaper = backdrop) {
        // The still extends under the system bars. Controls and their overlays share the same safe area.
        underlay()
        privatePhoneInput {
            Box(Modifier.fillMaxSize().safeTop().safeBottom()) { content() }
        }
    }
}

internal class ShellSlots<R>(
    val lock: @Composable () -> Unit,
    val desktop: @Composable (PhoneRoute.App<R>?) -> Unit,
    val scene: @Composable (PlaceId) -> Unit,
    val overlay: @Composable (Overlay) -> Unit,
) {
    constructor(
        lock: @Composable () -> Unit,
        home: @Composable () -> Unit,
        app: @Composable (PhoneRoute.App<R>) -> Unit,
        scene: @Composable (PlaceId) -> Unit,
        overlay: @Composable (Overlay) -> Unit,
    ) : this(lock, { route -> if (route == null) home() else app(route) }, scene, overlay)
}

internal val LocalPhonePreview = staticCompositionLocalOf { false }

private const val NORMAL = 1f
private const val BACK_SHRINK = 0.08f

/** State changes only on commit. The drag updates a layer on top of the real destination. */
@Composable
internal fun <R> shellLayers(
    readState: () -> PhoneUiState<R>,
    slots: ShellSlots<R>,
    commit: (BackTarget) -> Unit,
) {
    val state = readState()
    var behind by remember(state) { mutableStateOf<PhoneUiState<R>?>(null) }
    val scale = remember(state) { mutableFloatStateOf(NORMAL) }
    shareWindowScale(scale)
    shellBackHandler(readState, { behind = it }, { scale.floatValue = NORMAL - it * BACK_SHRINK }, commit)
    Box(Modifier.fillMaxSize()) {
        behind?.let { page -> shellPreview({ page }, slots) }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale.floatValue
                scaleY = scale.floatValue
            },
        ) {
            shellPage(readState, slots)
        }
    }
}

/** A destination behind a drag may draw but cannot mark rows read or accept actions. */
@Composable
private fun <R> shellPreview(
    destination: () -> PhoneUiState<R>,
    slots: ShellSlots<R>,
) {
    val owner = rememberLifecycleOwner(Lifecycle.State.CREATED)
    CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalPhonePreview provides true) {
        Box(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                },
        ) {
            shellPage(destination, slots)
        }
    }
}

@Composable
private fun <R> shellPage(
    readState: () -> PhoneUiState<R>,
    slots: ShellSlots<R>,
) {
    val state = readState()
    if (state.locked) {
        slots.lock()
        return
    }
    UnderCall {
        if (state.modal?.coversContext != true) {
            if (state.scene != null) slots.scene(state.scene) else slots.desktop(state.current as? PhoneRoute.App)
        }
        state.overlay?.let { slots.overlay(it) }
    }
}

@Stable
internal class ShellController<R>(
    initial: PhoneUiState<R>,
    private val leaveTitle: () -> Unit,
    private val pulse: () -> Unit,
    private val changed: (SavedPhone<R>) -> Unit,
) {
    var state by mutableStateOf(initial)
        private set
    private var visit by mutableStateOf(Any())
    val pageVisit =
        derivedStateOf {
            val page = state
            if (page.locked || page.scene != null || page.modal != null ||
                page.current !is PhoneRoute.App
            ) {
                null
            } else {
                visit
            }
        }
    val history = HistoryPlace()
    private var focusedThread: ThreadId? = null
    var thread: (AppId, R) -> ThreadId? = { _, _ -> null }

    fun reportThreadFocus(id: ThreadId?) {
        focusedThread = id
        history.beforeFocus?.invoke(id)
    }

    fun leave() = leaveTitle()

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

    /** Publish only the destination. The parent is a Back target, never an intermediate focus or save. */
    fun openChild(
        parent: PhoneRoute.App<R>,
        child: R,
    ) {
        val base = PhoneReducer.reduce(state, PhoneAction.OpenApp(parent.app, parent.route))
        if (base !== state) commit(PhoneReducer.reduce(base, PhoneAction.Push(child)))
    }

    /** The page he comes from stays under it, so that Back brings him there. */
    fun openOver(child: PhoneRoute.App<R>) = applyAction(PhoneAction.Push(child.route, child.app))

    /** The page of another app covers this one. One Back uncovers it, as [below] leaves it. */
    fun cover(
        page: PhoneRoute.App<R>,
        below: (R) -> R,
    ) {
        val top = state.current as? PhoneRoute.App ?: return applyAction(PhoneAction.OpenApp(page.app, page.route))
        val left = state.stack.replacingAt(state.stack.lastIndex, top.copy(route = below(top.route)))
        commit(state.copy(stack = left.adding(page)))
    }

    fun synchronize(frame: SessionState) = commit(state.withDirector(frame))

    private fun PhoneUiState<R>.visibleThread(): ThreadId? {
        val page = current as? PhoneRoute.App ?: return null
        if (locked || scene != null || modal?.coversContext == true) return null
        return thread(page.app, page.route)
    }

    private fun commit(next: PhoneUiState<R>) {
        val previous = state
        if (previous === next) return
        val moved = next.stack != previous.stack
        history.beforeFocus?.let { page ->
            val destination = next.visibleThread()
            // Focus may never change on an immediate return. Only rearm the still-focused reader.
            if (destination != previous.visibleThread()) page(destination?.takeIf { it == focusedThread })
        }
        // A notice and Back can restore the same stack before the next composition.
        if (moved) visit = Any()
        state = next
        if (moved || next.locked != previous.locked) changed(next.snapshot())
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
