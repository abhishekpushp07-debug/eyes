package studio.apps.chat.composer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val BAR_DP = 2

@Composable
internal fun autoSendProgress(
    timer: AutoSend,
    accent: Color,
    activeTimeMs: () -> Long,
) {
    Canvas(Modifier.fillMaxWidth().height(BAR_DP.dp)) {
        drawRect(accent, size = Size(size.width * timer.progress(activeTimeMs()), size.height))
    }
}
