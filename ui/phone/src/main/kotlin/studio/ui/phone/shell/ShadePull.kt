package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val CLOSED = 0f
private const val UNMEASURED = 0
private const val MIDPOINT = 0.5f
private const val OPEN = 1f

/** A status-bar gesture moves a full phone height. Only the shade layer observes the fraction. */
@Stable
internal class ShadePull(
    private val scope: CoroutineScope,
    private val sheet: FiniteAnimationSpec<Float>,
) {
    var fraction by mutableFloatStateOf(CLOSED)
        private set
    var shown by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    private var height = UNMEASURED

    fun measured(pixels: Int) {
        height = pixels
    }

    private var settling: Job? = null
    private var dragging = false

    val handle =
        Modifier.pointerInput(this) {
            detectVerticalDragGestures(
                onDragStart = {
                    dragging = true
                    settling?.cancel()
                },
                onDragCancel = { dismiss() },
                onDragEnd = { if (dragging) settle(fraction >= MIDPOINT) },
            ) { change, delta ->
                if (dragging && height > UNMEASURED) {
                    change.consume()
                    fraction = (fraction + delta / height).coerceIn(CLOSED, OPEN)
                    shown = fraction > CLOSED
                }
            }
        }

    fun dismiss() = settle(false)

    private fun settle(open: Boolean) {
        dragging = false
        settling?.cancel()
        ready = false
        val target = if (open) OPEN else CLOSED
        settling =
            scope.launch {
                if (fraction != target) {
                    animate(fraction, target, animationSpec = sheet) { value, _ ->
                        fraction = value.coerceIn(CLOSED, OPEN)
                    }
                }
                fraction = target
                shown = open
                ready = open
            }
    }
}

@Composable
internal fun rememberShadePull(animation: () -> FiniteAnimationSpec<Float>): ShadePull {
    val sheet = animation()
    val scope = rememberCoroutineScope()
    return remember(scope, sheet) { ShadePull(scope, sheet) }
}

internal val LocalShadePull = staticCompositionLocalOf<ShadePull?> { null }

/** Mount above the phone page. During travel neither the shade nor the page accepts a fresh tap. */
@Composable
internal fun shadeLayer(
    pull: ShadePull,
    page: @Composable () -> Unit,
    panel: @Composable (() -> Float) -> Unit,
) {
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { pull.measured(it.height) }) {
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
