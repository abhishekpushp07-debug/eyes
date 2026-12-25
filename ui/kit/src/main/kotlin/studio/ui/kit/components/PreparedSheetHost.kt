package studio.ui.kit.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * Keep one authorized interaction's lazy viewport measured. The closed sheet stays outside the clipped
 * window, without hit testing, accessibility, focus or Back ownership. Forget it on revocation.
 */
@Composable
public fun PreparedSheetHost(
    sheet: BottomSheet?,
    open: Boolean,
    onDismiss: () -> Unit,
    onOpened: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val visible = open && sheet != null
    Box(Modifier.fillMaxSize()) {
        val background = if (visible) Modifier.clearAndSetSemantics {} else Modifier
        Box(background.fillMaxSize()) { content() }
        if (sheet != null) {
            val manager = LocalFocusManager.current
            val focus = remember { PanelFocus() }
            DisposableEffect(visible, manager) {
                onDispose {
                    // Only the dismissed sheet can release its own keyboard trap.
                    if (visible && focus.held) manager.clearFocus(force = true)
                }
            }
            val guard = panelFocus(visible).onFocusChanged { focus.held = it.hasFocus }
            Box(
                guard.fillMaxSize().clipToBounds().layout { measurable, constraints ->
                    val child = measurable.measure(constraints)
                    layout(child.width, child.height) {
                        child.placeRelativeWithLayer(ORIGIN, if (visible) ORIGIN else child.height)
                    }
                },
            ) {
                ActiveOverlay(sheet, onDismiss, visible, prepared = true, onOpened = onOpened)
            }
        }
    }
}

private const val ORIGIN = 0

private class PanelFocus {
    var held = false
}

private fun panelFocus(visible: Boolean): Modifier {
    if (visible) return Modifier
    return Modifier.clearAndSetSemantics {}.focusProperties {
        canFocus = false
        onEnter = { cancelFocusChange() }
    }
}

/** Only a sheet mounted hidden already has an attached heading on its first visible frame. */
@Composable
internal fun FocusRequester.SheetHeadingFocus(
    title: String,
    visible: Boolean,
) {
    val startedHidden = remember { !visible }
    if (!visible) return
    if (startedHidden) {
        val opening = remember(title) { SheetOpening() }
        SideEffect { opening.deliver { requestFocus() } }
    } else {
        LaunchedEffect(title) { requestFocus() }
    }
}

internal class SheetOpening {
    private var sent = false

    fun animate(
        slide: Boolean,
        prepared: Boolean,
    ): Boolean = slide && (!prepared || !sent)

    fun deliver(callback: (() -> Unit)?) {
        if (sent) return
        sent = true
        callback?.invoke()
    }
}

/** A press, gesture or delayed settle belongs only to the overlay that accepted its start. */
internal class SheetDismissal(
    visible: Boolean,
) {
    private var active = visible

    fun request(
        overlay: Overlay,
        dismiss: () -> Unit,
    ) {
        if (active && overlay.canDismiss()) dismiss()
    }

    fun retire() {
        active = false
    }
}

/** Measure the whole sheet, even when just its prepared heading handles a pull. */
@Stable
internal class SheetDrag(
    measure: Modifier,
    drag: Modifier = Modifier,
    prepared: Boolean = false,
) {
    val panel: Modifier = if (prepared) measure else measure.then(drag)
    val grip: Modifier = if (prepared) drag else Modifier
}
