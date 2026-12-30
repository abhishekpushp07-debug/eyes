package studio.ui.phone.lock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

internal val LocalWidgetRows = staticCompositionLocalOf<State<List<String>>?> { null }

private const val ONE_LINE = 1
private const val MAX_SLOTS = 2

@Composable
internal fun widgetSlot(
    lines: State<List<String>>,
    style: TextStyle,
) {
    if (lines.value.isEmpty()) return
    Column {
        for (line in lines.value.take(MAX_SLOTS)) {
            BasicText(line, style = style, maxLines = ONE_LINE, overflow = TextOverflow.Ellipsis)
        }
    }
}
