package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private const val HORIZONTAL = 12
private const val VERTICAL = 5
private const val RADIUS = 16

@Composable
internal fun systemPill(
    content: PillContent,
    style: PillStyle,
    modifier: Modifier = Modifier,
    glyph: @Composable (String) -> Unit = {},
) {
    Row(
        modifier
            .background(style.background, RoundedCornerShape(RADIUS.dp))
            .padding(HORIZONTAL.dp, VERTICAL.dp)
            .semantics(mergeDescendants = true) { contentDescription = content.text },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content.glyph?.let { glyph(it) }
        BasicText(content.text, style = style.text)
    }
}
