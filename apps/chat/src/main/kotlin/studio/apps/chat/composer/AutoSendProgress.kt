package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val BAR_DP = 2
private const val COMPLETE = 1f
private const val START = 0L

@Immutable
internal data class SendProgress(
    val committedInputs: Int,
    val totalMs: Long,
    val remainingMs: Long,
    val paused: Boolean,
)

/** The director owns the send. Rejoining a paused line starts at its already elapsed fraction. */
@Composable
internal fun autoSendProgress(
    schedule: SendProgress,
    accent: Color,
    now: () -> Long = SystemClock::uptimeMillis,
) {
    if (schedule.paused) return
    val time = remember(schedule) { mutableLongStateOf(now()) }
    val timer =
        remember(schedule) {
            val total = schedule.totalMs.coerceAtLeast(START)
            val elapsed = (total - schedule.remainingMs).coerceIn(START, total)
            AutoSend {}.apply { ready(time.longValue - elapsed, total, true) }
        }
    LaunchedEffect(timer) {
        while (timer.progress(time.longValue) < COMPLETE) {
            withFrameNanos { time.longValue = now() }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(BAR_DP.dp)) {
        drawRect(accent, size = Size(size.width * timer.progress(time.longValue), size.height))
    }
}
