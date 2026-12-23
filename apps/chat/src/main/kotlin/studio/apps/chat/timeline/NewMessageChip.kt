package studio.apps.chat.timeline

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private const val BOTTOM_INDEX = 0
private const val START = 0f
private const val HORIZONTAL = 12
private const val VERTICAL = 8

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
    BasicText(
        text = label,
        style = style.text,
        modifier =
            modifier
                .background(style.background, CircleShape)
                .clickable(role = Role.Button, onClick = onTap)
                .padding(HORIZONTAL.dp, VERTICAL.dp),
    )
}

internal suspend fun <R> LazyListState.applyScroll(
    request: ScrollRequest,
    rows: Timeline<R>,
    distancePx: Float,
) {
    when (request) {
        ScrollRequest.Stay -> {
            return
        }

        ScrollRequest.SpringToBottom -> {
            if (distancePx > START && distancePx <= layoutInfo.viewportSize.height) {
                animateScrollBy(-distancePx, spring(stiffness = Spring.StiffnessMedium))
            }
            if (canScrollBackward) scrollToItem(BOTTOM_INDEX)
        }

        is ScrollRequest.FirstNew -> {
            rows.indexOf(request.key)?.let { scrollToItem(it) }
        }
    }
}
