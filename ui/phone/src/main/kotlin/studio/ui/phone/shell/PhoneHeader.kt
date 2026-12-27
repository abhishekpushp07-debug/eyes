package studio.ui.phone.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.offset
import studio.ui.kit.tokens.Dimens
import studio.ui.phone.plugin.AppRoute

private const val ORIGIN_PX = 0
private const val NO_HEADERS = 0
private const val NO_DESKTOP_LISTS = 0
private const val FULL_SCALE = 1f
private const val CENTER = 0.5f

private class HeaderSpace {
    val windowScale = mutableStateOf<FloatState?>(null)
    val headers = mutableIntStateOf(NO_HEADERS)
    val desktopLists = mutableIntStateOf(NO_DESKTOP_LISTS)
    val hasDesktopList get() = desktopLists.intValue > NO_DESKTOP_LISTS
    val holdsWindow = mutableStateOf(false)
    val thread = ThreadNoticeSlot()
    val pinned = derivedStateOf { holdsWindow.value || thread.inset.intValue > ORIGIN_PX }
    val windowInset = mutableIntStateOf(ORIGIN_PX)
    private val windowTop = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val windowOrigin: Map<AlignmentLine, Int> = mapOf(windowTop to ORIGIN_PX)
    val bottom = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val body = HorizontalAlignmentLine { a, b -> maxOf(a, b) }
    val requested = mutableIntStateOf(ORIGIN_PX)
    val noticePlaced = mutableStateOf(false)

    // Keep an empty slot ready for the first frame. A mounted card must reach the viewport.
    val noticeSlot =
        Modifier.onGloballyPositioned {
            noticePlaced.value = it.size.height == ORIGIN_PX || !it.boundsInWindow().isEmpty
        }

    // The launcher can keep an outgoing list mounted while Home is already current.
    fun reservesSlot(page: PhonePageLayout): Boolean =
        page == PhonePageLayout.ROOT_LIST || (page == PhonePageLayout.HOME && hasDesktopList)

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

    // A reused window may still report the previous header line after its owner has left.
    fun headerBottom(page: Placeable): Int =
        if (headers.intValue == NO_HEADERS) ORIGIN_PX else relative(page, bottom).coerceIn(ORIGIN_PX, page.height)

    // During measure the app layer may still carry its previous translation. Read both lines in that layer.
    private fun relative(
        page: Placeable,
        line: HorizontalAlignmentLine,
    ): Int = page[line].coerceAtLeast(ORIGIN_PX) - page[windowTop].coerceAtLeast(ORIGIN_PX)

    // A retained list may still report its previous gap. Never place a banner over its first row.
    fun fits(
        page: Placeable,
        top: Int,
        height: Int,
        list: Boolean,
        inset: Int,
    ): Boolean {
        if (page.width == ORIGIN_PX || top == page.height) return false
        if (!list) {
            val cleared = thread.requested.intValue == ORIGIN_PX || thread.inset.intValue == height
            return cleared && height <= page.height - top
        }
        if (headers.intValue == NO_HEADERS) return inset == height
        return height <= page.height - top && relative(page, body) == top + height
    }
}

internal val LocalNoticePlaced = staticCompositionLocalOf<State<Boolean>?> { null }

private val LocalHeaderSpace = staticCompositionLocalOf<HeaderSpace?> { null }

@Composable
internal fun shareWindowScale(scale: FloatState) {
    val space = LocalHeaderSpace.current ?: return
    DisposableEffect(space, scale) {
        space.windowScale.value = scale
        onDispose { if (space.windowScale.value === scale) space.windowScale.value = null }
    }
}

/** Follow the mounted list until its closing window actually leaves the desktop. */
@Composable
internal fun trackDesktopList(currentIsRoot: Boolean) {
    val space = LocalHeaderSpace.current ?: return
    if (!currentIsRoot || LocalPhonePreview.current) return
    DisposableEffect(space) {
        space.desktopLists.intValue++
        onDispose { space.desktopLists.intValue-- }
    }
}

@Composable
internal fun windowAlert(): State<Boolean>? = if (LocalPhonePreview.current) null else LocalHeaderSpace.current?.pinned

/** Inset the app alone so the launcher does not jump as a retained window closes. */
@Composable
internal fun Modifier.windowNoticeSpace(transform: GraphicsLayerScope.() -> Unit): Modifier {
    val space = LocalHeaderSpace.current
    if (space == null || LocalPhonePreview.current) return graphicsLayer(transform)
    return layout { measurable, constraints ->
        val inset = space.windowInset.intValue
        val child = measurable.measure(constraints.offset(vertical = -inset))
        layout(child.width, child.height + inset) { child.placeRelative(ORIGIN_PX, ORIGIN_PX) }
    }.graphicsLayer {
        // The outer height can stay constant across app changes, so placement may not run again.
        transform()
        translationY += space.windowInset.intValue
    }.layout { measurable, constraints ->
        val window = measurable.measure(constraints)
        layout(window.width, window.height, space.windowOrigin) {
            window.placeRelative(ORIGIN_PX, ORIGIN_PX)
        }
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
    val thread = space.thread
    Layout(
        modifier = modifier,
        content = {
            CompositionLocalProvider(LocalHeaderSpace provides space, LocalThreadNoticeSlot provides thread) {
                Box(Modifier.fillMaxSize(), content = content)
            }
            CompositionLocalProvider(LocalNoticePlaced provides space.noticePlaced) {
                Box(space.noticeSlot) { if (pageLayout != PhonePageLayout.SCENE) transient() }
            }
        },
    ) { children, constraints ->
        val bounds = constraints.copy(minHeight = ORIGIN_PX)
        val reserve = space.reservesSlot(pageLayout)
        val needsSpace = reserve || (thread.mounted && pageLayout.routeVisible)
        val notice = if (needsSpace) children.last().measure(bounds) else null
        space.requestSpace(notice, reserve)
        val gap = space.pageInset(constraints.maxHeight - Dimens.minTouchTarget.roundToPx())
        val inset = if (space.hasDesktopList) ORIGIN_PX else gap
        space.windowInset.intValue = gap - inset
        val page = children.first().measure(constraints.offset(vertical = -inset))
        val top = if (pageLayout.appVisible || notice != null) space.headerBottom(page) else ORIGIN_PX
        val slot = notice ?: children.last().measure(bounds.copy(maxHeight = page.height - top))
        val fits = space.fits(page, top, slot.height, reserve, gap)
        layout(page.width, page.height + inset) {
            page.placeRelative(ORIGIN_PX, inset)
            if (fits) placeNotice(slot, space, top, page.height) else space.noticePlaced.value = false
        }
    }
}

// The slot and active page are siblings. Both shrink around the page center on Back.
private fun Placeable.PlacementScope.placeNotice(
    slot: Placeable,
    space: HeaderSpace,
    top: Int,
    pageHeight: Int,
) {
    slot.placeRelativeWithLayer(ORIGIN_PX, top) {
        clip = true
        val scale = space.windowScale.value?.floatValue ?: FULL_SCALE
        scaleX = scale
        scaleY = scale
        translationY = ((pageHeight - size.height) * CENTER - top) * (FULL_SCALE - scale)
    }
}
