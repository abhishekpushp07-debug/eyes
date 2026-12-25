package studio.ui.kit.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.icons.Icons

private const val EDGE = 40
private const val MARK = 20
private const val CLEAR = 0f
private const val DOWN = 90f

/** What lies below the edge of a sheet announces itself until it is reached. Touches pass through to it. */
@Composable
public fun MoreBelow(
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    surface: Color = Studio.colors.surface2,
    tint: Color = Studio.colors.accent,
) {
    // Before its first measurement a list knows no end and would announce more on every first frame.
    if (scroll.maxValue == Int.MAX_VALUE || !scroll.canScrollForward) return
    val fade = remember(surface) { Brush.verticalGradient(listOf(surface.copy(alpha = CLEAR), surface)) }
    Box(modifier.fillMaxWidth().height(EDGE.dp).background(fade), contentAlignment = Alignment.BottomCenter) {
        Icon(Icons.Chevron, null, Modifier.size(MARK.dp).rotate(DOWN), tint)
    }
}
