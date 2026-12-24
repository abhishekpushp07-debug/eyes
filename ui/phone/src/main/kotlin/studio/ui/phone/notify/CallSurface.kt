package studio.ui.phone.notify

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import studio.kernel.ThreadId

private const val SINGLE = 1

@Composable
internal fun callSurface(
    seq: Long,
    row: CallRow,
    style: NoticeStyle<ThreadId>,
    missedColor: Color,
    open: (ThreadId) -> Unit,
) {
    val iconStyle =
        style.palette.title.copy(color = if (row.missed) missedColor else style.palette.title.color)
    val card =
        NoticeStyle<ThreadId>(style.palette, { BasicText("☎︎", style = iconStyle) }, style.description)
    val arrival = Arrival(seq, row.thread, row.contact, "${row.detail} · ${row.time.format()}")
    noticeCard(NoticeGroup(arrival, SINGLE), card) { open(row.thread) }
}

@Composable
internal fun callPill(
    row: CallRow,
    thread: ThreadId,
    palette: NoticePalette,
) {
    row.pill(thread)?.let { BasicText(it, style = palette.detail) }
}
