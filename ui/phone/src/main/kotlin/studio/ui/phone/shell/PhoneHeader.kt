package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import studio.ui.kit.tokens.Dimens
import studio.ui.phone.plugin.AppRoute

private const val ORIGIN_PX = 0

private class HeaderSpace {
    val bottom = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val body = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val requested = mutableIntStateOf(ORIGIN_PX)

    // A retained list may still report its previous gap. Never place a banner over its first row.
    fun fits(
        page: Placeable,
        top: Int,
        height: Int,
        list: Boolean,
    ): Boolean {
        if (height > page.height - top) return false
        return !list || top == ORIGIN_PX || page[body] == top + height
    }
}

private val LocalHeaderSpace = staticCompositionLocalOf<HeaderSpace?> { null }

/** Mark the whole header before sizing or padding it, so the list can make room below its measured bottom. */
@Composable
public fun Modifier.reportPhoneHeader(): Modifier {
    val space = LocalHeaderSpace.current ?: return this
    if (LocalPhonePreview.current) return this
    return layout { measurable, constraints ->
        val header = measurable.measure(constraints)
        // Keep the header fixed. Only reserve a complete notice with a usable row below it.
        val available = constraints.maxHeight - header.height - Dimens.minTouchTarget.roundToPx()
        val gap = space.requested.intValue.takeIf { it <= available } ?: ORIGIN_PX
        val height = header.height + gap
        layout(header.width, height, mapOf(space.bottom to header.height, space.body to height)) {
            header.placeRelative(ORIGIN_PX, ORIGIN_PX)
        }
    }
}

// The launcher can keep an outgoing app mounted during its closing animation.
private fun PhoneUiState<*>.visibleApp(): PhoneRoute.App<*>? =
    (current as? PhoneRoute.App<*>)?.takeIf { scene == null && !locked && modal == null }

/** Root lists make space below their marked header. A thread keeps its timeline viewport. */
@Composable
internal fun phonePage(
    state: PhoneUiState<*>,
    transient: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val space = remember { HeaderSpace() }
    val app = state.visibleApp()
    val route = app?.route
    val list = route is AppRoute && route.thread == null
    Layout(
        modifier = modifier,
        content = {
            CompositionLocalProvider(LocalHeaderSpace provides space) {
                Box(Modifier.fillMaxSize(), content = content)
            }
            Box(Modifier.clipToBounds()) { if (state.scene == null) transient() }
        },
    ) { children, constraints ->
        val bounds = constraints.copy(minHeight = ORIGIN_PX)
        val notice = if (list) children.last().measure(bounds) else null
        space.requested.intValue = notice?.height ?: ORIGIN_PX
        val page = children.first().measure(constraints)
        // A missing alignment line is Int.MIN_VALUE, so headerless pages start at zero.
        val top = if (app != null) page[space.bottom].coerceIn(ORIGIN_PX, page.height) else ORIGIN_PX
        val slot = notice ?: children.last().measure(bounds.copy(maxHeight = page.height - top))
        val fits = space.fits(page, top, slot.height, list)
        layout(page.width, page.height) {
            page.placeRelative(ORIGIN_PX, ORIGIN_PX)
            if (fits) slot.placeRelative(ORIGIN_PX, top)
        }
    }
}
