package studio.ui.kit.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CancellationException
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.SheetMotion.Companion.CLOSED
import studio.ui.kit.components.SheetMotion.Companion.OPEN
import studio.ui.kit.effects.OverlaySurface
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.layout.toEdges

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
        if (overlay != null) {
            // Ordinary callers rebuild their overlay on recomposition. Retire gestures when the page changes.
            key(overlay.heading(), overlay.canDismiss()) { ActiveOverlay(overlay, onDismiss) }
        }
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
    val window = remember(owner, visible, overlay.canDismiss()) { SheetDismissal(visible) }
    DisposableEffect(window) { onDispose { window.retire() } }
    val finish = { window.request(overlay, close) }
    val settleOrClose = { if (slide) motion.settle(CLOSED, done = finish) else close() }
    val dismiss = { window.request(overlay, settleOrClose) }
    motion.SheetBack(visible, slide && overlay.canDismiss(), dismiss)
    val draggable = overlay is BottomSheet && overlay.canDismiss()
    val drag =
        remember(window, motion, draggable) {
            if (!draggable) return@remember SheetDrag()
            motion.gestures(visible) { pixels ->
                window.request(overlay) { motion.release(pixels, !slide, finish) }
            }
        }
    OverlayLayer(overlay, { motion.fraction }, drag, visible, dismiss)
}

@Composable
private fun SheetMotion.SheetBack(
    visible: Boolean,
    slide: Boolean,
    dismiss: () -> Unit,
) {
    PredictiveBackHandler(enabled = visible) { events ->
        try {
            events.collect { if (slide) follow(it.progress) }
            dismiss()
        } catch (cancelled: CancellationException) {
            if (slide) settle(OPEN)
            throw cancelled
        }
    }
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
            .toEdges()
            .fillMaxSize()
            .graphicsLayer { alpha = CLOSED - progress() }
            .background(Studio.colors.scrim)
            .pointerInput(overlay, onDismiss) { detectTapGestures { if (overlay.canDismiss()) onDismiss() } },
    )
    val edge = if (sheet) Modifier else Modifier.safeTop().safeBottom().padding(horizontal = Studio.dimens.space24)
    val surface =
        Modifier
            .align(if (sheet) Alignment.BottomCenter else Alignment.Center)
            .then(edge)
            .widthIn(max = Studio.dimens.maxContentWidth)
            .fillMaxWidth()
            .then(if (sheet) Modifier.toEdges(WindowInsetsSides.Bottom) else Modifier)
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
    OverlaySurface(surface, sheet, visible, PANEL_TIER) { OverlayContent(overlay, focus, drag.grip) }
    focus.SheetHeadingFocus(title, visible)
}

/** The height in which a sheet shows its content before it scrolls. Unspecified outside a sheet. */
public val LocalSheetRoom: ProvidableCompositionLocal<Dp> = compositionLocalOf { Dp.Unspecified }

@Composable
private fun OverlayContent(
    overlay: Overlay,
    focus: FocusRequester,
    grip: Modifier,
) {
    val gap = Arrangement.spacedBy(Studio.dimens.space12)
    val edge = Studio.dimens.space24
    val position = rememberScrollState()
    val scroll = Modifier.verticalScroll(position)
    val title = Modifier.focusRequester(focus).focusable()
    when (overlay) {
        is SystemDialog -> {
            Column(Modifier.padding(edge), verticalArrangement = gap) {
                Column(Modifier.weight(REST, fill = false).then(scroll), verticalArrangement = gap) {
                    Text(overlay.title, title, style = Studio.type.header)
                    Text(overlay.body, color = Studio.colors.onSurfaceMedium)
                }
                DialogActions(overlay)
            }
        }

        is BottomSheet -> {
            // The sheet goes on behind the navigation bar. Its last row stays above.
            val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            val bar = safe.only(WindowInsetsSides.Bottom).asPaddingValues()
            Column(Modifier.fillMaxWidth().padding(bar)) {
                SheetHeader(overlay, title, grip)
                BoxWithConstraints {
                    val room = maxHeight
                    Column(
                        scroll.fillMaxWidth().padding(start = edge, end = edge, bottom = edge),
                        verticalArrangement = gap,
                    ) {
                        CompositionLocalProvider(LocalSheetRoom provides room) { overlay.content() }
                    }
                    MoreBelow(position, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(
    sheet: BottomSheet,
    title: Modifier,
    grip: Modifier,
) {
    val edge = Studio.dimens.space24
    Column(
        Modifier
            .fillMaxWidth()
            .then(grip)
            .padding(start = edge, end = edge, top = edge, bottom = Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        if (sheet.canDismiss()) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(Studio.dimens.space32, Studio.dimens.space4)
                    .background(Studio.colors.outline, Studio.shapes.pill),
            )
        }
        Text(sheet.label, title.heading(), style = Studio.type.header)
    }
}

private const val PANEL_TIER = 2
private const val REST = 1f

@Composable
private fun DialogActions(dialog: SystemDialog) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        dialog.secondary?.let { QuietButton(it.label, it.onClick) }
        QuietButton(dialog.confirm.label, dialog.confirm.onClick)
    }
}
