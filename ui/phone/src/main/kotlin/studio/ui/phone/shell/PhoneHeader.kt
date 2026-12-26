package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
    val desktopList = mutableStateOf(false)
    val holdsWindow = mutableStateOf(false)
    val bottom = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val body = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val requested = mutableIntStateOf(ORIGIN_PX)

    fun reservesSlot(visible: PhoneRoute<*>?): Boolean =
        when (visible) {
            PhoneRoute.Home -> desktopList.value
            is PhoneRoute.App<*> -> visible.route.let { it is AppRoute && it.thread == null }
            null -> false
        }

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

/** Follow the mounted list until its closing window actually leaves the desktop. */
@Composable
internal fun trackDesktopList(currentIsRoot: Boolean) {
    val space = LocalHeaderSpace.current ?: return
    if (!currentIsRoot || LocalPhonePreview.current) return
    DisposableEffect(space) {
        space.desktopList.value = true
        onDispose { space.desktopList.value = false }
    }
}

@Composable
internal fun windowAlert(): State<Boolean>? =
    if (LocalPhonePreview.current) null else LocalHeaderSpace.current?.holdsWindow

/** Mark the whole header before sizing or padding it, so the list can make room below its measured bottom. */
@Composable
public fun Modifier.reportPhoneHeader(): Modifier {
    val space = LocalHeaderSpace.current ?: return this
    if (LocalPhonePreview.current) return this
    DisposableEffect(space) { onDispose { space.holdsWindow.value = false } }
    return layout { measurable, constraints ->
        val header = measurable.measure(constraints)
        // Keep the header fixed. Only reserve a complete notice with a usable row below it.
        val available = constraints.maxHeight - header.height - Dimens.minTouchTarget.roundToPx()
        val gap = space.requested.intValue.takeIf { it <= available } ?: ORIGIN_PX
        // The window transform also moves alignment lines. Pin before the parent reads them.
        space.holdsWindow.value = gap > ORIGIN_PX
        val height = header.height + gap
        layout(header.width, height, mapOf(space.bottom to header.height, space.body to height)) {
            header.placeRelative(ORIGIN_PX, ORIGIN_PX)
        }
    }
}

// The launcher can keep an outgoing app mounted during its closing animation.
private fun PhoneUiState<*>.visibleRoute(): PhoneRoute<*>? =
    current.takeIf { scene == null && !locked && modal == null }

/** Root lists make space below their marked header. A thread keeps its timeline viewport. */
@Composable
internal fun phonePage(
    state: PhoneUiState<*>,
    transient: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val space = remember { HeaderSpace() }
    val visible = state.visibleRoute()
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
        val reserve = space.reservesSlot(visible)
        val notice = if (reserve) children.last().measure(bounds) else null
        space.requested.intValue = notice?.height ?: ORIGIN_PX
        val page = children.first().measure(constraints)
        // A missing alignment line is Int.MIN_VALUE, so headerless pages start at zero.
        val top =
            if (visible is PhoneRoute.App<*> ||
                reserve
            ) {
                page[space.bottom].coerceIn(ORIGIN_PX, page.height)
            } else {
                ORIGIN_PX
            }
        val slot = notice ?: children.last().measure(bounds.copy(maxHeight = page.height - top))
        val fits = space.fits(page, top, slot.height, reserve)
        layout(page.width, page.height) {
            page.placeRelative(ORIGIN_PX, ORIGIN_PX)
            if (fits) slot.placeRelative(ORIGIN_PX, top)
        }
    }
}
