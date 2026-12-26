package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.offset
import studio.ui.kit.tokens.Dimens
import studio.ui.phone.plugin.AppRoute

private const val ORIGIN_PX = 0
private const val NO_HEADERS = 0

private class HeaderSpace {
    val headers = mutableIntStateOf(NO_HEADERS)
    val desktopList = mutableStateOf(false)
    val holdsWindow = mutableStateOf(false)
    val thread = ThreadNoticeSlot()
    val pinned = derivedStateOf { holdsWindow.value || thread.inset.intValue > ORIGIN_PX }
    val windowInset = mutableIntStateOf(ORIGIN_PX)
    val bottom = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val body = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val requested = mutableIntStateOf(ORIGIN_PX)

    // The launcher can keep an outgoing list mounted while Home is already current.
    fun reservesSlot(page: PhonePageLayout): Boolean =
        page == PhonePageLayout.ROOT_LIST || (page == PhonePageLayout.HOME && desktopList.value)

    // Reserve once, either below the list header or inside the timeline above its composer.
    fun requestSpace(
        notice: Placeable?,
        list: Boolean,
    ) {
        val height = notice?.height ?: ORIGIN_PX
        requested.intValue = if (list) height else ORIGIN_PX
        thread.requested.intValue = if (list) ORIGIN_PX else height
    }

    // An unmarked app has no header to reserve a gap. Keep its bottom edge fixed.
    fun pageInset(available: Int): Int {
        if (headers.intValue != NO_HEADERS) return ORIGIN_PX
        val gap = requested.intValue.takeIf { it <= available } ?: ORIGIN_PX
        holdsWindow.value = gap > ORIGIN_PX
        return gap
    }

    // A retained list may still report its previous gap. Never place a banner over its first row.
    fun fits(
        page: Placeable,
        top: Int,
        height: Int,
        list: Boolean,
        inset: Int,
    ): Boolean {
        if (!list) {
            val cleared = thread.requested.intValue == ORIGIN_PX || thread.inset.intValue == height
            return cleared && height <= page.height - top
        }
        if (headers.intValue == NO_HEADERS) return inset == height
        return height <= page.height - top && page[body] == top + height
    }
}

internal val LocalNoticePlaced = staticCompositionLocalOf<State<Boolean>?> { null }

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
internal fun windowAlert(): State<Boolean>? = if (LocalPhonePreview.current) null else LocalHeaderSpace.current?.pinned

/** Inset the app alone so the launcher does not jump as a retained window closes. */
@Composable
internal fun Modifier.windowNoticeSpace(): Modifier {
    val space = LocalHeaderSpace.current ?: return this
    if (LocalPhonePreview.current) return this
    return layout { measurable, constraints ->
        val inset = space.windowInset.intValue
        val child = measurable.measure(constraints.offset(vertical = -inset))
        layout(child.width, child.height + inset) { child.placeRelative(ORIGIN_PX, inset) }
    }
}

/** Mark the whole header before sizing or padding it, so the list can make room below its measured bottom. */
@Composable
public fun Modifier.reportPhoneHeader(): Modifier {
    val space = LocalHeaderSpace.current ?: return this
    if (LocalPhonePreview.current) return this
    DisposableEffect(space) {
        space.headers.intValue++
        onDispose {
            space.headers.intValue--
            if (space.headers.intValue == NO_HEADERS) space.holdsWindow.value = false
        }
    }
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

internal enum class PhonePageLayout {
    SCENE,
    COVERED,
    HOME,
    ROOT_LIST,
    APP,
    ;

    val appVisible: Boolean get() = this == ROOT_LIST || this == APP
    val routeVisible: Boolean get() = this == HOME || appVisible
}

// Keep arbitrary plugin routes out of the layout boundary. Mount and size are read during measure.
internal fun PhoneUiState<*>.pageLayout(): PhonePageLayout {
    if (scene != null) return PhonePageLayout.SCENE
    if (locked || modal != null) return PhonePageLayout.COVERED
    return when (val page = current) {
        PhoneRoute.Home -> {
            PhonePageLayout.HOME
        }

        is PhoneRoute.App<*> -> {
            val route = page.route
            if (route is AppRoute && route.thread == null) PhonePageLayout.ROOT_LIST else PhonePageLayout.APP
        }
    }
}

/** Root lists make space below their marked header. Threads opt in inside their own viewport. */
@Composable
internal fun phonePage(
    pageLayout: PhonePageLayout,
    transient: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val space = remember { HeaderSpace() }
    val placed = remember { mutableStateOf(false) }
    val thread = space.thread
    Layout(
        modifier = modifier,
        content = {
            CompositionLocalProvider(LocalHeaderSpace provides space, LocalThreadNoticeSlot provides thread) {
                Box(Modifier.fillMaxSize(), content = content)
            }
            CompositionLocalProvider(LocalNoticePlaced provides placed) {
                Box(Modifier.clipToBounds()) { if (pageLayout != PhonePageLayout.SCENE) transient() }
            }
        },
    ) { children, constraints ->
        val bounds = constraints.copy(minHeight = ORIGIN_PX)
        val reserve = space.reservesSlot(pageLayout)
        val needsSpace = reserve || (thread.mounted && pageLayout.routeVisible)
        val notice = if (needsSpace) children.last().measure(bounds) else null
        space.requestSpace(notice, reserve)
        val gap = space.pageInset(constraints.maxHeight - Dimens.minTouchTarget.roundToPx())
        val inset = if (space.desktopList.value) ORIGIN_PX else gap
        space.windowInset.intValue = gap - inset
        val page = children.first().measure(constraints.offset(vertical = -inset))
        // A missing alignment line is Int.MIN_VALUE, so headerless pages start at zero.
        val top =
            if (pageLayout.appVisible || notice != null) {
                page[space.bottom].coerceIn(ORIGIN_PX, page.height)
            } else {
                ORIGIN_PX
            }
        val slot = notice ?: children.last().measure(bounds.copy(maxHeight = page.height - top))
        val fits = space.fits(page, top, slot.height, reserve, gap)
        layout(page.width, page.height + inset) {
            page.placeRelative(ORIGIN_PX, inset)
            placed.value = fits
            if (fits) slot.placeRelative(ORIGIN_PX, top)
        }
    }
}
