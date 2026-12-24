package studio.ui.kit.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.ui.kit.Studio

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
            val guard = if (visible) Modifier else Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false }
            Box(
                guard.fillMaxSize().clipToBounds().layout { measurable, constraints ->
                    val child = measurable.measure(constraints)
                    layout(child.width, child.height) {
                        child.placeRelativeWithLayer(ORIGIN, if (visible) ORIGIN else child.height)
                    }
                },
            ) {
                ActiveOverlay(sheet, onDismiss, visible, Studio.motion.preparedEntry, onOpened)
            }
        }
    }
}

private const val ORIGIN = 0
