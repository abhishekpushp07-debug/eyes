package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout

private const val ORIGIN_PX = 0

private val LocalHeaderBottom = staticCompositionLocalOf<HorizontalAlignmentLine?> { null }

/** Mark the whole app header. Its bottom travels with the measured page and disappears with the row. */
@Composable
public fun Modifier.reportPhoneHeader(): Modifier {
    val bottom = LocalHeaderBottom.current ?: return this
    if (LocalPhonePreview.current) return this
    return layout { measurable, constraints ->
        val header = measurable.measure(constraints)
        layout(header.width, header.height, mapOf(bottom to header.height)) {
            header.placeRelative(ORIGIN_PX, ORIGIN_PX)
        }
    }
}

/** Banners and bursts share one clipped slot without consuming any of the page's height. */
@Composable
internal fun phonePage(
    state: PhoneUiState<*>,
    transient: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val bottom = remember { HorizontalAlignmentLine { a, b -> maxOf(a, b) } }
    // The launcher can keep the outgoing app mounted during its closing animation.
    val inApp = state.current is PhoneRoute.App<*> && state.scene == null && !state.locked && state.modal == null
    Layout(
        modifier = modifier,
        content = {
            CompositionLocalProvider(LocalHeaderBottom provides bottom) {
                Box(Modifier.fillMaxSize(), content = content)
            }
            Box(Modifier.clipToBounds()) { if (state.scene == null) transient() }
        },
    ) { children, constraints ->
        val page = children.first().measure(constraints)
        // A missing alignment line is Int.MIN_VALUE, so headerless pages start at zero.
        val top = if (inApp) page[bottom].coerceIn(ORIGIN_PX, page.height) else ORIGIN_PX
        val slot = children.last().measure(constraints.copy(minHeight = ORIGIN_PX, maxHeight = page.height - top))
        layout(page.width, page.height) {
            page.placeRelative(ORIGIN_PX, ORIGIN_PX)
            slot.placeRelative(ORIGIN_PX, top)
        }
    }
}
