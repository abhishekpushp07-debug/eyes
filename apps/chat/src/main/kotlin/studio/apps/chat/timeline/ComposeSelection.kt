package studio.apps.chat.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.rememberControlAction

private const val TINT = 0.2f
private const val CLEAR = 0f
private const val SPACE = 12
private const val TARGET = 48
private const val EVEN = 1f

internal class ConversationSelection(
    tick: () -> Unit,
) {
    private val selected = mutableStateOf<Long?>(null)
    val state = Selection(tick) { selected.value = it }

    fun tint(key: Long): Float = if (selected.value == key) TINT else CLEAR

    fun activeKey(): Long? = selected.value
}

@Composable
internal fun Modifier.selectMessage(
    key: Long,
    selection: Selection,
    longPressLabel: String,
): Modifier =
    key(key, selection) {
        val select =
            rememberControlAction {
                selection.longPress(key)
                true
            }
        val clear = rememberControlAction { selection.clear() }
        semantics {
            onLongClick(label = longPressLabel, action = select)
            onClick(action = clear)
        }.combinedClickable(
            onLongClickLabel = longPressLabel,
            onLongClick = { if (!select()) return@combinedClickable },
            hapticFeedbackEnabled = false,
            onClick = { if (!clear()) return@combinedClickable },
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
