package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
    )

    private var cut by mutableStateOf(Cut(false))
    private var selection by mutableStateOf<TextPress?>(null)
    private var reply by mutableStateOf<(() -> Boolean)?>(null)
    private var label by mutableStateOf<String?>(null)

    var short: Boolean
        get() = cut.short
        set(value) {
            if (value != short) cut = Cut(value)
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
