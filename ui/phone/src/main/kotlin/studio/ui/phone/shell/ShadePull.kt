package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.layout.fromEdges
import studio.ui.kit.layout.toEdges
import studio.ui.kit.tokens.minimumTouchTarget

private const val CLOSED = 0f
private const val UNMEASURED = 0
private const val TRAVEL = 0.25f
private const val FLING_DP_PER_SECOND = 1_000
private const val OPEN = 1f

/** A status-bar gesture moves a full phone height. Only the shade layer observes the fraction. */
@Stable
internal class ShadePull(
    private val scope: CoroutineScope,
    private val sheet: FiniteAnimationSpec<Float>,
    private val access: ResumeAccess,
) {
    var fraction by mutableFloatStateOf(CLOSED)
        private set

    // Never revive a held action, even if the shade opens and closes between frames.
    var uncoveredInterval by mutableStateOf<Any?>(Any())
        private set
    val shown: Boolean get() = uncoveredInterval == null
    var ready by mutableStateOf(false)
        private set
    private var height = UNMEASURED

    fun measured(pixels: Int) {
        height = pixels
    }

    private var settling: Job? = null

    fun openHandle(
        label: String,
        allowed: () -> Boolean = { true },
    ): Modifier =
        dragHandle(opening = true)
            .semantics {
                // Retire the action without making the clock observe shade transitions.
                val resumed = access.current
                val interval = uncoveredInterval
                val action =
                    CustomAccessibilityAction(label) {
                        interval != null && interval === uncoveredInterval && resumed() && allowed() && open()
                    }
                customActions = listOf(action)
            }.minimumTouchTarget()

    val handle: Modifier get() = openHandle("Notifications")

    val closeHandle = dragHandle(opening = false)

    private fun dragHandle(opening: Boolean): Modifier =
        Modifier.pointerInput(this, opening) {
            val fling = FLING_DP_PER_SECOND.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val available = if (opening) !shown else ready
                if (height <= UNMEASURED || !available) return@awaitEachGesture
                val drag = startDrag(down, opening) ?: return@awaitEachGesture
                val velocity = VelocityTracker()
                velocity.addPosition(down.uptimeMillis, down.position)
                velocity.addPosition(drag.uptimeMillis, drag.position)
                finishDrag(drag, velocity, opening, fling)
            }
        }

    private suspend fun AwaitPointerEventScope.startDrag(
        down: PointerInputChange,
        opening: Boolean,
    ): PointerInputChange? {
        var movement = CLOSED
        val drag =
            awaitVerticalTouchSlopOrCancellation(down.id) { change, slop ->
                if (if (opening) slop > CLOSED else slop < CLOSED) {
                    change.consume()
                    movement = slop
                }
            } ?: return null
        settling?.cancel()
        shift(movement)
        return drag
    }

    private suspend fun AwaitPointerEventScope.finishDrag(
        drag: PointerInputChange,
        velocity: VelocityTracker,
        opening: Boolean,
        fling: Float,
    ) {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == drag.id }
            if (change == null || change.isConsumed) {
                settle(!opening)
                return
            }
            velocity.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) {
                val speed = velocity.calculateVelocity().y
                val open =
                    if (opening) {
                        fraction >= TRAVEL || speed >= fling
                    } else {
                        fraction > OPEN - TRAVEL &&
                            speed > -fling
                    }
                settle(open)
                return
            }
            shift(change.positionChange().y)
            change.consume()
        }
    }

    private fun shift(pixels: Float) {
        fraction = (fraction + pixels / height).coerceIn(CLOSED, OPEN)
        if (fraction > CLOSED) uncoveredInterval = null
    }

    private fun open(): Boolean {
        if (shown) return false
        settle(true)
        return true
    }

    fun dismiss() = settle(false)

    private fun settle(open: Boolean) {
        settling?.cancel()
        ready = false
        if (open) uncoveredInterval = null
        val target = if (open) OPEN else CLOSED
        settling =
            scope.launch {
                if (fraction != target) {
                    animate(fraction, target, animationSpec = sheet) { value, _ ->
                        fraction = value.coerceIn(CLOSED, OPEN)
                    }
                }
                fraction = target
                if (!open && shown) uncoveredInterval = Any()
                ready = open
            }
    }
}

@Composable
internal fun rememberShadePull(animation: () -> FiniteAnimationSpec<Float>): ShadePull {
    val sheet = animation()
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    val access = remember(owner) { ResumeAccess(owner.lifecycle) }
    return remember(scope, sheet, access) { ShadePull(scope, sheet, access) }
}

internal val LocalShadePull = staticCompositionLocalOf<ShadePull?> { null }

internal val LocalPageVisit = staticCompositionLocalOf<State<Any?>?> { null }

private val standaloneAccess: () -> Boolean = { true }

/**
 * Capture this callback with an action and check it on activation. A shade pull or a
 * committed app route change retires it, even if the same page returns before a frame.
 * A lock, scene or modal suspends access without replacing the visit. Standalone pages stay open.
 */
@Composable
public fun rememberPageAccess(): (() -> Boolean)? {
    val page = LocalPageVisit.current
    val pull = LocalShadePull.current
    if (page == null && pull == null) return standaloneAccess
    val visit = page?.value
    val interval = pull?.uncoveredInterval
    if (page != null && (visit == null || LocalPhonePreview.current)) return null
    if (pull != null && interval == null) return null
    return remember(page, visit, pull, interval) {
        { page?.value === visit && pull?.uncoveredInterval === interval }
    }
}

/** Mount above the phone page. During travel neither the shade nor the page accepts a fresh tap. */
@Composable
internal fun shadeLayer(
    pull: ShadePull,
    page: @Composable () -> Unit,
    panel: @Composable (() -> Float) -> Unit,
) {
    // The panel travels the whole glass, so the finger is measured against it.
    Box(
        Modifier
            .toEdges()
            .onSizeChanged { pull.measured(it.height) }
            .fromEdges()
            .fillMaxSize(),
    ) {
        val behind = if (pull.shown) Modifier.clearAndSetSemantics {} else Modifier
        Box(behind.fillMaxSize()) {
            CompositionLocalProvider(LocalShadePull provides pull, content = page)
        }
        if (pull.shown) {
            BackHandler { pull.dismiss() }
            val barrier =
                if (pull.ready) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            Box(barrier.fillMaxSize()) {
                CompositionLocalProvider(LocalShadePull provides pull) { panel { pull.fraction } }
            }
        }
    }
}
