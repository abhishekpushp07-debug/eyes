package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

@Composable
internal fun attachmentSlot(
    size: PixelSize,
    surface: Color,
    modifier: Modifier = Modifier,
    caption: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val width = with(density) { size.width.toDp() }
    val height = with(density) { size.height.toDp() }
    Column(modifier) {
        Box(Modifier.size(width, height).background(surface), contentAlignment = Alignment.Center) { content() }
        caption()
    }
}
