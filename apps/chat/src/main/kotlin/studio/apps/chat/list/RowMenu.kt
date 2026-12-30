package studio.apps.chat.list

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import studio.apps.chat.ChatRoute
import studio.apps.chat.LocalThreadAccess
import studio.apps.chat.PressBounds
import studio.apps.chat.ThreadAccess
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Surface
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.LocalArgumentLinks

private const val SINGLE_OWNER = 1
private const val CELL_WEIGHT = 1f
private const val EDGE = 0
private const val MENU_TIER = 2
private const val HIDDEN = 0f
private const val SHOWN = 1f

private val LocalMenuVisible = staticCompositionLocalOf { false }

internal enum class RowOption { INFO, SEARCH }

@Stable
internal class RowMenu(
    val thread: ThreadId,
    private val search: SearchEntry,
    private val open: (ChatRoute.Info) -> Unit,
) {
    fun show(tick: () -> Unit): List<RowOption> {
        tick()
        return RowOption.entries
    }

    fun enabled(option: RowOption): Boolean = option != RowOption.SEARCH || search.enabled

    fun hint(option: RowOption): String? = if (enabled(option)) null else search.hint

    fun select(option: RowOption) {
        when (option) {
            RowOption.INFO -> open(ChatRoute.Info(thread))
            RowOption.SEARCH -> search.open(SearchScope.Thread(thread))
        }
    }
}

@Composable
internal fun rowMenu(
    menu: RowMenu,
    label: (RowOption) -> String,
    style: RowStyle,
    dismiss: () -> Unit,
) {
    val close = rememberUpdatedState(dismiss)
    // The popup owns another view. Keep the launching page's access for every option.
    val access = LocalThreadAccess.current
    val session = remember(menu, access) { MenuSession(access) { close.value() } }
    // A menu is a window too, and nobody misses it when the phone rings.
    val called = LocalGlass.current?.called == true
    LaunchedEffect(called) { if (called) session.close() }
    Popup(RowMenuPosition, onDismissRequest = session::close, properties = PopupProperties(focusable = true)) {
        rowMenuSurface(menu, label, style, session)
    }
}

// ACTION_OUTSIDE closes the window before Compose disposes its accessible controls.
private class MenuSession(
    private val access: ThreadAccess?,
    private val dismiss: () -> Unit,
) {
    private var closed = false

    fun close() {
        if (closed) return
        closed = true
        dismiss()
    }

    fun choose(action: () -> Boolean): Boolean {
        if (closed || access?.available() == false || !action()) return false
        close()
        return true
    }
}

/** The popup parent is the pressed row or the overflow button, never the screen. */
internal object RowMenuPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val lastX = (windowSize.width - popupContentSize.width).coerceAtLeast(EDGE)
        val lastY = (windowSize.height - popupContentSize.height).coerceAtLeast(EDGE)
        val right = anchorBounds.right - popupContentSize.width
        val end = if (layoutDirection == LayoutDirection.Ltr) right else anchorBounds.left
        val above = anchorBounds.top - popupContentSize.height
        val below = anchorBounds.bottom
        val moreRoomBelow = anchorBounds.top < windowSize.height - below
        val top = if (below <= lastY || (above < EDGE && moreRoomBelow)) below else above
        return IntOffset(end.coerceIn(EDGE, lastX), top.coerceIn(EDGE, lastY))
    }
}

@Composable
private fun rowMenuSurface(
    menu: RowMenu,
    label: (RowOption) -> String,
    style: RowStyle,
    session: MenuSession,
) {
    val attach = LocalArgumentLinks.current?.offer(Target.Thread(menu.thread))
    val size = Studio.dimens
    val shape = Studio.shapes.card
    val reduced = Studio.reduceMotion
    val motion = Studio.motion.pillIn.spec
    val progress = remember(menu, reduced) { Animatable(if (reduced) SHOWN else HIDDEN) }
    LaunchedEffect(progress) { if (!reduced) progress.animateTo(SHOWN, motion) }
    // A transparent graphics layer still accepts pointer and accessibility actions.
    // Popup's own layer is transparent until placement, even with reduced motion.
    val placed = remember(menu) { mutableStateOf(false) }
    val visible = remember(progress, placed) { derivedStateOf { placed.value && progress.value > HIDDEN } }
    val panel =
        Modifier
            .onGloballyPositioned { placed.value = true }
            .padding(size.space8)
            .graphicsLayer { alpha = progress.value }
            .shadow(size.space4, shape)
    Surface(tier = MENU_TIER, modifier = panel, shape = shape) {
        CompositionLocalProvider(LocalMenuVisible provides visible.value) {
            Column(
                Modifier
                    .widthIn(min = size.minTouchTarget)
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = size.space4),
            ) {
                if (attach != null) attachOption(session, attach)
                for (option in RowOption.entries) {
                    val select = {
                        menu.select(option)
                        true
                    }
                    session.menuOption(label(option), menu.hint(option), style, select, menu.enabled(option))
                }
                messageOptions(menu.thread, style, session)
            }
        }
    }
}

@Composable
private fun attachOption(
    session: MenuSession,
    attach: () -> Boolean,
) {
    val enabled = LocalMenuVisible.current
    val use = rememberControlAction { enabled && session.choose(attach) }
    // A disabled clickable can otherwise deliver a held press to the next enabled offer.
    key(enabled, attach) {
        QuietButton(
            Studio.lexicon.text(LexKeys.ARGUMENT_USE),
            { if (!use()) return@QuietButton },
            if (enabled) Modifier.semantics { onClick(action = use) } else Modifier.clearAndSetSemantics { disabled() },
            enabled = enabled,
        )
    }
}

@Composable
private fun messageOptions(
    thread: ThreadId,
    style: RowStyle,
    session: MenuSession,
) {
    val access = LocalEarlierAccess.current ?: return
    val lex = Studio.lexicon
    val texts = access.photos.textOptions(thread)
    val photos = access.photos.options(thread)
    val paired = texts.size > SINGLE_OWNER || photos.isNotEmpty()
    for (option in texts) {
        key(option) {
            val text = remember { option }
            val reply = lex.text(text.actionKey)
            val hold = lex.text(LexKeys.DECISION_SHOW_OPTIONS)
            if (paired) {
                val detail = lex.text(LexKeys.MEDIA_SEPARATOR) + text.description
                FlowRow(Modifier.fillMaxWidth()) {
                    val cell = Modifier.weight(CELL_WEIGHT).widthIn(min = Studio.dimens.minTouchTarget)
                    Box(cell) {
                        session.menuOption(reply + detail, null, style, text.reply, text.canReply)
                    }
                    Box(cell) { session.menuOption(hold + detail, null, style, text.select) }
                }
            } else {
                session.menuOption(reply, text.description, style, text.reply, text.canReply)
                session.menuOption(hold, text.description, style, text.select)
            }
            if (text.selected) session.menuOption(lex.text(LexKeys.CHAT_BACK), text.description, style, text.clear)
        }
    }
    // A hold or narrow viewport can prevent a reveal while the photo is still actionable.
    for (option in photos) {
        key(option) {
            val photo = remember { option }
            val reply = lex.text(LexKeys.LIVE_REPLY_ACTION)
            session.menuOption(reply, photo.description, style, photo.reply, photo.canReply)
            session.menuOption(lex.text(LexKeys.CHAT_PHOTO), photo.description, style, photo.open)
            session.menuOption(lex.text(LexKeys.DECISION_SHOW_OPTIONS), photo.description, style, photo.select)
        }
    }
    val reveal = access.offer(thread) ?: return
    val show = lex.text(LexKeys.MEDIA_SHOW_IN_CHAT)
    session.menuOption(lex.text(LexKeys.CHAT_EARLIER_MESSAGE), show, style, reveal)
}

@Composable
private fun MenuSession.menuOption(
    label: String,
    detail: String?,
    style: RowStyle,
    action: () -> Boolean,
    enabled: Boolean = true,
) {
    // An attachment can shift even Info and Search out from under an existing press.
    val press = remember { PressBounds() }
    DisposableEffect(press, action) {
        onDispose { press.interrupt() }
    }
    val item = press.modifier.fillMaxWidth().defaultMinSize(minHeight = Studio.dimens.minTouchTarget)
    val target =
        if (enabled && LocalMenuVisible.current) {
            val active = rememberControlAction { press.accepts() && choose(action) }
            item
                .semantics {
                    onClick(
                        action = active,
                    )
                }.clickable(role = Role.Button) { if (!active()) return@clickable }
        } else {
            item.semantics(mergeDescendants = true) {
                role = Role.Button
                disabled()
            }
        }
    Box(target.padding(horizontal = Studio.dimens.space16), contentAlignment = Alignment.CenterStart) {
        Column {
            BasicText(label, style = style.palette.title)
            if (detail != null) BasicText(detail, style = style.palette.detail)
        }
    }
}
