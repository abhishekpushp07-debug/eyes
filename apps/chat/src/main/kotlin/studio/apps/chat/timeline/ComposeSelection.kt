package studio.apps.chat.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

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

internal fun Modifier.selectMessage(
    key: Long,
    selection: Selection,
    longPressLabel: String,
): Modifier =
    combinedClickable(
        onLongClickLabel = longPressLabel,
        onLongClick = { selection.longPress(key) },
        hapticFeedbackEnabled = false,
        onClick = { selection.clear() },
    )

@Composable
internal fun selectionActions(
    selection: ConversationSelection,
    toolWaiting: Boolean,
    style: TextStyle,
    label: (SelectionAction) -> String,
    perform: (Long, SelectionAction) -> Unit,
) {
    val key = selection.activeKey() ?: return
    Row(Modifier.fillMaxWidth()) {
        for (action in selection.state.actions(toolWaiting)) {
            BasicText(
                label(action),
                Modifier
                    .weight(EVEN)
                    .clickable(role = Role.Button) { perform(key, action) }
                    .sizeIn(minWidth = TARGET.dp, minHeight = TARGET.dp)
                    .padding(SPACE.dp),
                style = style,
            )
        }
    }
}
