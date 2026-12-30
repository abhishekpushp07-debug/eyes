package studio.ui.phone.shell

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.Overlay as KitOverlay

internal val LocalAlertAccess = compositionLocalOf<() -> Boolean> { { true } }
private val LocalPhoneOverlay = staticCompositionLocalOf<PhoneOverlaySlot?> { null }

/** App menus belong to the phone window. Standalone pages can still mount without a phone. */
@Composable
public fun PhoneOverlayHost(
    overlay: KitOverlay?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val slot = LocalPhoneOverlay.current
    if (slot == null) return OverlayHost(overlay, onDismiss, modifier, content)
    Box(modifier.fillMaxSize()) { content() }
    if (overlay != null) {
        val page =
            when (overlay) {
                is BottomSheet -> overlay.label
                is SystemDialog -> overlay.title
            }
        key(page) {
            slot.offer(open = true, prepared = false, onDismiss = onDismiss) { _, dismiss ->
                phoneSheet(overlay, dismiss)
            }
        }
    }
}

/** Keep the authorized picker measured, including while another surface owns the window. */
@Composable
public fun PhonePreparedSheetHost(
    sheet: BottomSheet?,
    open: Boolean,
    onDismiss: () -> Unit,
    onOpened: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val slot = LocalPhoneOverlay.current
    if (slot == null) return PreparedSheetHost(sheet, open, onDismiss, onOpened, content)
    Box(Modifier.fillMaxSize()) { content() }
    if (sheet != null) {
        slot.offer(open, prepared = true, onDismiss = onDismiss) { visible, dismiss ->
            PreparedSheetHost(sheet, visible, dismiss, onOpened) {}
        }
    }
}

@Composable
internal fun phoneSheet(
    overlay: KitOverlay,
    dismiss: () -> Unit,
) {
    OverlayHost(overlay, dismiss) {}
}

@Composable
internal fun dialogFocus(): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return Modifier.focusRequester(focus).focusProperties { onExit = { cancelFocusChange() } }.focusGroup()
}

/** The shade, status, page and navigation strip are all behind the same accessibility boundary. */
@Composable
internal fun phoneOverlayLayer(
    surfaces: InstalledSurfaces,
    content: @Composable () -> Unit,
) {
    val slot = remember(surfaces) { PhoneOverlaySlot() }
    val phone = surfaces.installation
    val feedback = remember(phone) { AnswerMiss(phone.owner, phone.tools.choices).also { surfaces.late = it::movedOn } }
    val state = surfaces.mount.controller.state
    val layer = state.overlay?.takeUnless { state.locked }
    val occupied = layer != null && !layer.pinned
    // The same feedback row must stay visible above both the page and a full-screen tool.
    feedback.Provide {
        val covered = occupied || slot.showing
        // Clearing semantics hides the page but cannot revoke an action held by an accessibility service.
        val interval = if (covered) null else remember { Any() }
        val current by rememberUpdatedState(interval)
        val allowed = remember(interval) { { interval != null && interval === current } }
        val page = if (covered) coveredPage else Modifier
        Box(page.fillMaxSize()) {
            CompositionLocalProvider(
                LocalPhoneOverlay provides slot,
                LocalAlertAccess provides allowed,
                LocalAnswerLead provides surfaces.lead,
                content = content,
            )
        }
        slot.render(occupied || state.locked)
        if (layer != null) surfaces.draw(layer)
    }
}

/** Something stands in front of this page: nobody reads, touches or writes in it. */
internal val coveredPage =
    Modifier
        .clearAndSetSemantics {}
        .focusProperties {
            canFocus = false
            onEnter = { cancelFocusChange() }
        }.focusGroup()
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }

private class Panel(
    val dismiss: () -> Unit,
    val draw: @Composable (Boolean, () -> Unit) -> Unit,
)

/** Only the request that acquired the slot can release it. A question retires a menu instead of suspending it. */
private class PhoneOverlaySlot {
    private var current by mutableStateOf<Panel?>(null)
    private var measured by mutableStateOf<Panel?>(null)
    val showing: Boolean get() = current != null

    @Composable
    fun offer(
        open: Boolean,
        prepared: Boolean,
        onDismiss: () -> Unit,
        draw: @Composable (Boolean, () -> Unit) -> Unit,
    ) {
        if (LocalPhonePreview.current) return
        val context = currentCompositionLocalContext
        val close by rememberUpdatedState(onDismiss)
        val body by rememberUpdatedState(draw)
        val locals by rememberUpdatedState(context)
        val owner =
            remember(this) {
                Panel({ close() }) { visible, dismiss ->
                    CompositionLocalProvider(locals) { body(visible, dismiss) }
                }
            }
        if (prepared) {
            DisposableEffect(owner) {
                measured = owner
                onDispose { if (measured === owner) measured = null }
            }
        }
        if (open) {
            DisposableEffect(owner) {
                val previous = current
                current = owner
                previous?.dismiss()
                onDispose { if (current === owner) current = null }
            }
        }
    }

    @Composable
    fun render(blocked: Boolean) {
        val request = current
        val picker = measured
        if (request != null && blocked) SideEffect { retire(request) }
        if (picker != null) {
            key(picker) { picker.draw(!blocked && picker === request) { retire(picker) } }
        }
        if (request != null && request !== picker && !blocked) {
            key(request) { request.draw(true) { retire(request) } }
        }
    }

    private fun retire(owner: Panel) {
        if (current !== owner) return
        current = null
        owner.dismiss()
    }
}
