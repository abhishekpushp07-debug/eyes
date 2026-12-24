package studio.ui.kit.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.Studio

@Immutable
public sealed interface Overlay

@Immutable
public class BottomSheet(
    public val label: String,
    public val content: @Composable () -> Unit,
) : Overlay

@Immutable
public class DialogAction(
    public val label: String,
    public val onClick: () -> Unit,
)

@Immutable
public class SystemDialog(
    public val title: String,
    public val body: String,
    public val confirm: DialogAction,
    public val secondary: DialogAction? = null,
    public val required: Boolean = false,
) : Overlay

internal fun Overlay.canDismiss(): Boolean = this !is SystemDialog || !required

internal fun shouldDismiss(
    fraction: Float,
    velocityInHeights: Float,
): Boolean =
    when {
        velocityInHeights >= FLING -> true
        velocityInHeights <= -FLING -> false
        else -> fraction > THRESHOLD
    }

private const val FLING = 1.5f
private const val THRESHOLD = 0.4f
private const val OPEN = 0f
private const val CLOSED = 1f

/** Progress always measures the fraction of the current sheet height below the viewport. */
private class SheetMotion(
    private val scope: CoroutineScope,
    private val spec: FiniteAnimationSpec<Float>,
    initial: Float,
) {
    var height = CLOSED
    var fraction by mutableFloatStateOf(initial)
        private set
    private var settling: Job? = null

    fun stop() {
        settling?.cancel()
    }

    fun follow(progress: Float) {
        settling?.cancel()
        fraction = progress.coerceIn(OPEN, CLOSED)
    }

    fun release(
        pixels: Float,
        close: () -> Unit,
    ) {
        val velocity = pixels / height
        if (shouldDismiss(fraction, velocity)) settle(CLOSED, velocity, done = close) else settle(OPEN, velocity)
    }

    fun settle(
        target: Float,
        velocity: Float = OPEN,
        animation: FiniteAnimationSpec<Float> = spec,
        done: () -> Unit = {},
    ) {
        settling?.cancel()
        settling =
            scope.launch {
                animate(fraction, target, velocity, animation) { value, _ ->
                    fraction = value.coerceIn(OPEN, CLOSED)
                }
                done()
            }
    }
}

private const val PREPARED_TRAVEL = 0.06f

private class OpenSignal {
    private var sent = false

    fun deliver(callback: (() -> Unit)?) {
        if (sent) return
        sent = true
        callback?.invoke()
    }
}

private fun SheetMotion.enter(
    slide: Boolean,
    prepared: FiniteAnimationSpec<Float>?,
    opened: () -> Unit,
) {
    when {
        !slide -> opened()
        prepared == null -> settle(OPEN, done = opened)
        else -> {
            follow(PREPARED_TRAVEL)
            settle(OPEN, animation = prepared, done = opened)
        }
    }
}

/** One shell-owned slot. While it is occupied, the phone underneath leaves the accessibility tree. */
@Composable
public fun OverlayHost(
    overlay: Overlay?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        val background = if (overlay == null) Modifier else Modifier.clearAndSetSemantics { }
        Box(background.fillMaxSize()) { content() }
        if (overlay != null) ActiveOverlay(overlay, onDismiss)
    }
}

@Composable
internal fun BoxScope.ActiveOverlay(
    overlay: Overlay,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    entry: FiniteAnimationSpec<Float>? = null,
    onOpened: (() -> Unit)? = null,
) {
    val spec = Studio.motion.sheetUp.spec
    val slide = overlay is BottomSheet && !Studio.reduceMotion
    val scope = rememberCoroutineScope()
    val motion = remember(slide, spec) { SheetMotion(scope, spec, if (slide) CLOSED else OPEN) }
    val close by rememberUpdatedState(onDismiss)
    val opened by rememberUpdatedState(onOpened)
    val ready = remember(visible) { OpenSignal() }
    DisposableEffect(motion, visible) {
        if (visible) {
            motion.enter(slide, entry) { ready.deliver(opened) }
        }
        onDispose { motion.stop() }
    }
    val dismiss = {
        if (overlay.canDismiss()) {
            if (slide) motion.settle(CLOSED, done = close) else close()
        }
    }
    PredictiveBackHandler(enabled = visible) { events ->
        try {
            events.collect { if (slide) motion.follow(it.progress) }
            dismiss()
        } catch (cancelled: CancellationException) {
            if (slide) motion.settle(OPEN)
            throw cancelled
        }
    }
    val drag =
        Modifier
            .onSizeChanged { motion.height = it.height.toFloat().coerceAtLeast(CLOSED) }
            .draggable(
                state = rememberDraggableState { motion.follow(motion.fraction + it / motion.height) },
                orientation = Orientation.Vertical,
                onDragStopped = { pixels -> motion.release(pixels, close) },
            )
    OverlayLayer(overlay, { motion.fraction }, drag, visible, dismiss)
}

@Composable
internal fun BoxScope.OverlayLayer(
    overlay: Overlay,
    progress: () -> Float,
    drag: Modifier,
    onDismiss: () -> Unit,
) {
    OverlayLayer(overlay, progress, drag, true, onDismiss)
}

@Composable
private fun BoxScope.OverlayLayer(
    overlay: Overlay,
    progress: () -> Float,
    drag: Modifier,
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val sheet = overlay is BottomSheet
    val title = overlay.heading()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = CLOSED - progress() }
            .background(Studio.colors.scrim)
            .pointerInput(overlay, onDismiss) { detectTapGestures { if (overlay.canDismiss()) onDismiss() } },
    )
    val edge = if (sheet) Modifier else Modifier.padding(horizontal = Studio.dimens.space24)
    val surface =
        Modifier
            .align(if (sheet) Alignment.BottomCenter else Alignment.Center)
            .then(edge)
            .widthIn(max = Studio.dimens.maxContentWidth)
            .fillMaxWidth()
            .graphicsLayer { if (sheet) translationY = size.height * progress() }
            .then(if (sheet) drag else Modifier)
            .pointerInput(Unit) { detectTapGestures {} }
            .semantics {
                isTraversalGroup = true
                paneTitle = title
                if (overlay.canDismiss()) {
                    dismiss {
                        onDismiss()
                        true
                    }
                }
            }.focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
    Surface(tier = PANEL_TIER, modifier = surface, shape = if (sheet) Studio.shapes.sheet else Studio.shapes.card) {
        OverlayContent(overlay, focus)
    }
    if (visible) LaunchedEffect(title) { focus.requestFocus() }
}

private fun Overlay.heading(): String =
    when (this) {
        is BottomSheet -> label
        is SystemDialog -> title
    }

@Composable
private fun OverlayContent(
    overlay: Overlay,
    focus: FocusRequester,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(Studio.dimens.space24),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        if (overlay is BottomSheet) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(Studio.dimens.space32, Studio.dimens.space4)
                    .background(Studio.colors.outline, Studio.shapes.pill),
            )
        }
        Text(overlay.heading(), Modifier.focusRequester(focus).focusable(), style = Studio.type.header)
        when (overlay) {
            is BottomSheet -> overlay.content()
            is SystemDialog -> DialogBody(overlay)
        }
    }
}

private const val PANEL_TIER = 2

@Composable
private fun DialogBody(dialog: SystemDialog) {
    Text(dialog.body, color = Studio.colors.onSurfaceMedium)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        dialog.secondary?.let { QuietButton(it.label, it.onClick) }
        QuietButton(dialog.confirm.label, dialog.confirm.onClick)
    }
}
