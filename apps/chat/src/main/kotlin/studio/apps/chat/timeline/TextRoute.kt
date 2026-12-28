package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import studio.apps.chat.PressBounds
import studio.apps.chat.rememberControlAction
import studio.script.model.LexKeys

internal val LocalTextRoute = staticCompositionLocalOf<TextRoute?> { null }

internal class TextPress(
    val press: PressBounds,
    val select: () -> Boolean,
    val clear: () -> Boolean,
    val selected: () -> Selection.Pick,
)

internal data class TextOption(
    private val route: TextRoute,
    private val actions: TextPress,
    private val respond: (() -> Boolean)?,
    private val tokens: List<Any>,
    val description: String,
) {
    val selected = actions.selected().key != null
    val actionKey get() = route.actionKey
    val canReply get() = respond != null
    val reply = { route.option() == this && respond?.invoke() == true }
    val select = { route.option() == this && actions.select() }
    val clear = { selected && route.option() == this && actions.clear() }
}

internal const val NO_TEXT_GAP = 0

internal data class TextRecovery(
    val gap: Int,
    private val tokens: List<Any>,
) : RevealCut

// A receipt merges the child's Reply into the selectable parent. Route both from that parent's cut.
internal class TextRoute(
    private val routes: PhotoRoutes,
    val seq: Int,
    val actionKey: String = LexKeys.LIVE_REPLY_ACTION,
    private val canReply: () -> Boolean,
) {
    // Two placements can cross the target and return before the old actions leave composition.
    private class Cut(
        val short: Boolean,
        val whole: Boolean = false,
    )

    private var cut by mutableStateOf(Cut(false))
    private var selection by mutableStateOf<TextPress?>(null)
    private var reply by mutableStateOf<(() -> Boolean)?>(null)
    private var label by mutableStateOf<String?>(null)

    private var reservation by mutableStateOf<Pair<Any, Int>?>(null)
    private var gap = NO_TEXT_GAP
    val reserved get() = reservation?.takeIf { it.first === selection?.press?.token }?.second ?: NO_TEXT_GAP

    fun reserve(height: Int) {
        reservation = if (height > NO_TEXT_GAP) selection?.press?.token?.let { it to height } else null
    }

    // A delayed footer measurement must not recover a reused row or a superseded direct action.
    fun recovery(whole: Rect? = null): TextRecovery? {
        if (gap <= NO_TEXT_GAP) return null
        val press = selection?.press ?: return null
        val row = press.token ?: return null
        val crop = press.exposed?.visibleInRoot() ?: return null
        if (whole != null && (!cut.whole || crop != whole)) return null
        // The upper corner can still request a reveal when More supplies the full target.
        val header = routes.token()
        val padding = if (header == null) gap else NO_TEXT_GAP
        return TextRecovery(padding, listOfNotNull(this, row, cut, routes.interval, crop, header))
    }

    var short: Boolean
        get() = cut.short
        set(value) = measure(value, false, NO_TEXT_GAP)

    // A compact line can be fully painted while part of its touch target is still outside the list.
    fun measure(
        clipped: Boolean,
        whole: Boolean,
        missing: Int,
    ) {
        gap = if (clipped) missing else NO_TEXT_GAP
        val compact = gap > NO_TEXT_GAP && whole
        if (cut.short != clipped || cut.whole != compact) cut = Cut(clipped, compact)
    }

    @Composable
    fun bindReply(action: () -> Boolean) {
        DisposableEffect(this, action) {
            reply = action
            onDispose { if (reply === action) reply = null }
        }
    }

    @Composable
    fun bindLabel(description: String) {
        DisposableEffect(this, description) {
            label = description
            onDispose { label = null }
        }
    }

    @Composable
    fun bindSelection(
        press: PressBounds,
        select: () -> Boolean,
        clear: () -> Boolean,
        selected: () -> Selection.Pick,
    ) {
        DisposableEffect(this, press, select, clear, selected) {
            val binding = TextPress(press, select, clear, selected)
            selection = binding
            routes.textRows[seq] = this@TextRoute
            onDispose {
                if (selection === binding) {
                    selection = null
                    if (routes.textRows[seq] === this@TextRoute) routes.textRows.remove(seq)
                }
            }
        }
    }

    fun option(): TextOption? {
        val edge = cut.takeIf { it.short } ?: return null
        val press = selection ?: return null
        val action = reply ?: return null
        val description = label ?: return null
        val header = routes.token() ?: return null
        val row = press.press.token ?: return null
        if (routes.textRows[seq] !== this || !press.press.visible()) return null
        val tokens = listOf(edge, header, row, action, press.selected())
        return TextOption(this, press, action.takeIf { canReply() }, tokens, description)
    }

    @Composable
    fun direct(): (() -> Boolean)? {
        if (option() != null) return null
        val issued = cut
        val fallback = if (issued.short) routes.interval else null
        return rememberControlAction {
            issued === cut && (fallback == null || fallback === routes.interval) && option() == null
        }
    }
}
