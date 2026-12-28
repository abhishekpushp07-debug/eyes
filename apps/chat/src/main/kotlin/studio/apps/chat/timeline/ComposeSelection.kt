package studio.apps.chat.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.PressBounds
import studio.apps.chat.gesture.expandedTouchBounds
import studio.apps.chat.messageBounds
import studio.apps.chat.proof.LocalMessageProof
import studio.apps.chat.rememberControlAction

private const val TINT = 0.2f
private const val SPACE = 12
private const val TARGET = 48
private const val EVEN = 1f

@Stable
internal class ConversationSelection(
    tick: () -> Unit,
) {
    val state = Selection(tick)
    val jump = JumpMotion()

    fun tint(key: Long): Float = if (state.key == key) TINT else jump.tint(key)

    fun activeKey(): Long? = state.key
}

@Composable
internal fun Modifier.selectMessage(
    key: Long,
    selection: Selection,
    longPressLabel: String,
): Modifier {
    val route = LocalTextRoute.current?.takeIf { it.seq.toLong() == key }
    return key(key, selection, route) {
        val press = remember { PressBounds(if (route != null) mutableStateOf(null) else null) }
        val select =
            rememberControlAction {
                selection.longPress(key)
                true
            }
        val clear = rememberControlAction { selection.clear() }
        // A forwarded label may remain visible after the selectable text has left the viewport.
        val source = messageBounds().then(LocalMessageProof.current)
        if (route == null) {
            source.selectable(press, longPressLabel, select, clear)
        } else {
            route.bindSelection(press, select, clear) { selection.pick }
            val measured = source.measureTextRoute(route)
            val direct = route.direct()
            val owner =
                if (direct == null) {
                    measured.then(press.modifier).semantics(mergeDescendants = true) {}
                } else {
                    val hold = rememberControlAction { direct() && select() }
                    val tap = rememberControlAction { direct() && clear() }
                    measured.selectable(press, longPressLabel, hold, tap)
                }
            if (route.reserved > NO_TEXT_GAP) {
                owner.sizeIn(minWidth = TARGET.dp, minHeight = TARGET.dp).wrapContentSize()
            } else {
                owner
            }
        }
    }
}

@Composable
private fun Modifier.measureTextRoute(route: TextRoute): Modifier {
    val minimum = with(LocalDensity.current) { TARGET.dp.roundToPx().toFloat() }
    val target = Size(minimum, minimum)
    val access = LocalEarlierAccess.current
    val reserved = route.reserved
    return onGloballyPositioned {
        val viewport =
            access
                ?.current
                ?.edges
                ?.viewport
                ?.takeIf { frame -> frame.isAttached }
                ?: it.findRootCoordinates()
        val frame = viewport.visibleInRoot()
        val area = it.expandedTouchBounds(target).intersect(frame)
        val visible = it.visibleInRoot()
        val short = !visible.isEmpty && minOf(area.width, area.height) < minimum
        val room = minOf(frame.width, frame.height) >= minimum
        val gap = if (room) (minimum.toInt() - it.size.height).coerceAtLeast(NO_TEXT_GAP) else NO_TEXT_GAP
        route.measure(short, visible.height == it.size.height.toFloat(), gap)
        val inside = area.top > frame.top && area.bottom + reserved <= frame.bottom
        if (reserved > NO_TEXT_GAP && (short || area.isEmpty || inside)) route.reserve(NO_TEXT_GAP)
    }
}

private fun Modifier.selectable(
    press: PressBounds,
    longPressLabel: String,
    select: () -> Boolean,
    clear: () -> Boolean,
): Modifier =
    semantics {
        onLongClick(label = longPressLabel, action = select)
        onClick(action = clear)
    }.then(press.modifier)
        .combinedClickable(
            onLongClickLabel = longPressLabel,
            onLongClick = { if (!press.accepts() || !select()) return@combinedClickable },
            hapticFeedbackEnabled = false,
            onClick = { if (!press.accepts() || !clear()) return@combinedClickable },
        )

@Composable
internal fun selectionActions(
    selection: ConversationSelection,
    toolWaiting: Boolean,
    style: TextStyle,
    label: (SelectionAction) -> String,
    perform: (Long, SelectionAction) -> Unit,
) {
    val row = selection.activeKey() ?: return
    Row(Modifier.fillMaxWidth()) {
        for (action in selection.state.actions(toolWaiting)) {
            key(row, action) {
                val active =
                    rememberControlAction {
                        if (selection.activeKey() != row) return@rememberControlAction false
                        perform(row, action)
                        true
                    }
                BasicText(
                    label(action),
                    Modifier
                        .weight(EVEN)
                        .semantics { onClick(action = active) }
                        .clickable(role = Role.Button) { if (!active()) return@clickable }
                        .sizeIn(minWidth = TARGET.dp, minHeight = TARGET.dp)
                        .padding(SPACE.dp),
                    style = style,
                )
            }
        }
    }
}
