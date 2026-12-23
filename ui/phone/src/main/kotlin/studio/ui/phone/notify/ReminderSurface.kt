package studio.ui.phone.notify

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import studio.kernel.ThreadId

private const val ICON = 32
private const val LINE = 2
private const val OUTER = 0.43f
private const val MINUTE_HAND = 0.28f
private const val HOUR_HAND = 0.18f
private const val SINGLE = 1

@Composable
internal fun reminderSurface(
    row: ReminderRow,
    palette: NoticePalette,
    label: String,
    banner: Boolean,
    dismiss: (ReminderRow) -> Unit,
) {
    if (row.dismissed) return
    val arrival = Arrival(row.seq, row, row.quoted, row.clock)
    val style = NoticeStyle<ReminderRow>(palette, { clockGlyph(palette.title.color) }, { label })
    noticeCard(NoticeGroup(arrival, SINGLE), style, announce = banner) { dismiss(row.tap()) }
}

@Composable
internal fun reminderPill(
    row: ReminderRow,
    thread: ThreadId,
    palette: NoticePalette,
) {
    row.pill(thread)?.let { BasicText(it, style = palette.detail) }
}

@Composable
private fun clockGlyph(color: Color) {
    val stroke = remember { Stroke() }
    Canvas(Modifier.size(ICON.dp)) {
        val line = LINE.dp.toPx()
        drawCircle(color, size.minDimension * OUTER, style = stroke)
        drawLine(color, center, Offset(center.x, center.y - size.height * MINUTE_HAND), line)
        drawLine(color, center, Offset(center.x + size.width * HOUR_HAND, center.y), line)
    }
}
