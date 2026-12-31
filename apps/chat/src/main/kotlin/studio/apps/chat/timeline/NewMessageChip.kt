package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.rememberControlAction
import studio.ui.phone.lock.answersToTheLast

private const val BOTTOM_INDEX = 0
private const val HORIZONTAL = 12
private const val VERTICAL = 8

@Immutable
internal data class PillStyle(
    val background: Color,
    val text: TextStyle,
)

@Composable
internal fun newMessagesChip(
    label: String,
    style: PillStyle,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active =
        rememberControlAction {
            onTap()
            true
        }
    BasicText(
        text = label,
        style = style.text,
        modifier =
            modifier
                .background(style.background, CircleShape)
                .semantics { onClick(action = active) }
                .answersToTheLast { if (!active()) return@answersToTheLast }
                .clickable(role = Role.Button) { if (!active()) return@clickable }
                .padding(HORIZONTAL.dp, VERTICAL.dp),
    )
}

internal suspend fun LazyListState.applyScroll(
    request: ScrollRequest,
    rows: () -> Timeline<*>,
    reduced: Boolean,
) {
    when (request) {
        ScrollRequest.Stay -> {
            return
        }

        ScrollRequest.SpringToBottom -> {
            if (reduced) scrollToItem(BOTTOM_INDEX) else animateScrollToItem(BOTTOM_INDEX)
        }

        is ScrollRequest.FirstNew -> {
            positionUnread(request.key, rows)
        }
    }
}
