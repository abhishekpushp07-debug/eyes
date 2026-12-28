package studio.apps.chat.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.PressBounds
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
): Modifier =
    key(key, selection) {
        val press = remember { PressBounds() }
        val select =
            rememberControlAction {
                selection.longPress(key)
                true
            }
        val clear = rememberControlAction { selection.clear() }
        // A forwarded label may remain visible after the selectable text has left the viewport.
        messageBounds()
            .then(LocalMessageProof.current)
            .semantics {
                onLongClick(label = longPressLabel, action = select)
                onClick(action = clear)
            }.then(press.modifier)
            .combinedClickable(
                onLongClickLabel = longPressLabel,
                onLongClick = { if (!press.accepts() || !select()) return@combinedClickable },
                hapticFeedbackEnabled = false,
                onClick = { if (!press.accepts() || !clear()) return@combinedClickable },
            )
    }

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
