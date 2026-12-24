package studio.apps.chat.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private const val SPACE = 8

@Immutable
internal data class UnreadDivider(
    val first: Long,
    val count: Int,
)

@Composable
internal fun unreadDivider(
    divider: UnreadDivider,
    label: (Int) -> String,
    style: TextStyle,
) {
    val line = Modifier.fillMaxWidth().padding(SPACE.dp).semantics { liveRegion = LiveRegionMode.Polite }
    Box(line, contentAlignment = Alignment.Center) { BasicText(label(divider.count), style = style) }
}
