package studio.ui.kit.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
    slide: Boolean,
) {
    var height = CLOSED
    var fraction by mutableFloatStateOf(if (slide) CLOSED else OPEN)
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
        immediate: Boolean,
        close: () -> Unit,
    ) {
        val velocity = pixels / height
        val dismiss = shouldDismiss(fraction, velocity)
        when {
            immediate -> if (dismiss) close() else follow(OPEN)
            dismiss -> settle(CLOSED, velocity, done = close)
            else -> settle(OPEN, velocity)
        }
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

    fun enter(
        slide: Boolean,
        prepared: FiniteAnimationSpec<Float>?,
        opened: () -> Unit,
    ) {
        if (!slide) {
            follow(OPEN)
            opened()
            return
        }
        if (prepared != null) follow(PREPARED_TRAVEL)
        settle(OPEN, animation = prepared ?: spec, done = opened)
    }
}

private const val PREPARED_TRAVEL = 0.06f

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
    prepared: Boolean = false,
    onOpened: (() -> Unit)? = null,
) {
    val spec = Studio.motion.sheetUp.spec
    val slide = overlay is BottomSheet && !Studio.reduceMotion
    val entry = if (prepared) Studio.motion.preparedEntry else null
    val scope = rememberCoroutineScope()
    val owner = overlay.takeIf { prepared }
    val ready = remember(visible) { SheetOpening() }
    val intro = ready.animate(slide, prepared)
    val motion = remember(slide, spec, owner) { SheetMotion(scope, spec, intro) }
    val close by rememberUpdatedState(onDismiss)
    val opened by rememberUpdatedState(onOpened)
    DisposableEffect(motion, visible) {
        if (visible) motion.enter(intro, entry) { ready.deliver(opened) }
        onDispose { motion.stop() }
    }
    val window = remember(owner, visible) { SheetDismissal(visible) }
    DisposableEffect(window) { onDispose { window.retire() } }
    val finish = { window.request(overlay, close) }
    val settleOrClose = { if (slide) motion.settle(CLOSED, done = finish) else close() }
    val dismiss = { window.request(overlay, settleOrClose) }
    PredictiveBackHandler(enabled = visible) { events ->
        try {
            events.collect { if (slide && overlay.canDismiss()) motion.follow(it.progress) }
            dismiss()
        } catch (cancelled: CancellationException) {
            if (slide) motion.settle(OPEN)
            throw cancelled
        }
    }
    val panel = Modifier.onSizeChanged { motion.height = it.height.toFloat().coerceAtLeast(CLOSED) }
    val follow = remember(window, motion) { DraggableState { motion.follow(motion.fraction + it / motion.height) } }
    val release: suspend CoroutineScope.(Float) -> Unit = { pixels ->
        window.request(overlay) { motion.release(pixels, prepared && !slide, finish) }
    }
    val drag = Modifier.draggable(follow, Orientation.Vertical, enabled = visible, onDragStopped = release)
    OverlayLayer(overlay, { motion.fraction }, SheetDrag(panel, drag, prepared), visible, dismiss)
}

@Composable
internal fun BoxScope.OverlayLayer(
    overlay: Overlay,
    progress: () -> Float,
    drag: Modifier,
    onDismiss: () -> Unit,
) {
    OverlayLayer(overlay, progress, SheetDrag(drag), true, onDismiss)
}

@Composable
private fun BoxScope.OverlayLayer(
    overlay: Overlay,
    progress: () -> Float,
    drag: SheetDrag,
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
            .then(if (sheet && overlay.canDismiss()) drag.panel else Modifier)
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
        OverlayContent(overlay, focus, drag.grip)
    }
    if (visible) LaunchedEffect(title) { focus.requestFocus() }
}

@Composable
private fun OverlayContent(
    overlay: Overlay,
    focus: FocusRequester,
    grip: Modifier,
) {
    val gap = Arrangement.spacedBy(Studio.dimens.space12)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(Studio.dimens.space24), verticalArrangement = gap) {
        val header: @Composable ColumnScope.() -> Unit = {
            if (overlay is BottomSheet && overlay.canDismiss()) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(Studio.dimens.space32, Studio.dimens.space4)
                        .background(Studio.colors.outline, Studio.shapes.pill),
                )
            }
            Text(overlay.heading(), Modifier.focusRequester(focus).focusable(), style = Studio.type.header)
        }
        // A prepared handle must receive the drag before its scrollable parent.
        if (grip == Modifier || !overlay.canDismiss()) {
            header()
        } else {
            Column(Modifier.fillMaxWidth().then(grip), verticalArrangement = gap, content = header)
        }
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
