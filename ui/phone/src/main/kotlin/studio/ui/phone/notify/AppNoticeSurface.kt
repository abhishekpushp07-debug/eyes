package studio.ui.phone.notify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.kernel.AppId

private const val SINGLE = 1
private const val ICON = 36
private const val CORNER = 11
private const val TINT = 0.12f

@Composable
internal fun appNoticeSurface(
    seq: Long,
    row: AppNotice,
    style: NoticeStyle<AppId>,
    dismiss: (AppNotice) -> Unit,
) {
    if (row.dismissed) return
    val arrival = Arrival(seq, row.app, row.label, row.lines.joinToString("\n"))
    val card =
        NoticeStyle<AppId>(
            style.palette,
            icon = { item ->
                if (row.icon != null) style.icon(item) else letterIcon(row.letter, style.palette)
            },
            description = style.description,
        )
    noticeCard(NoticeGroup(arrival, SINGLE), card) { dismiss(row.tap()) }
}

@Composable
internal fun letterIcon(
    initial: String,
    palette: NoticePalette,
) {
    val surface = palette.title.color.copy(alpha = TINT)
    val icon = Modifier.size(ICON.dp).background(surface, RoundedCornerShape(CORNER.dp))
    Box(icon, contentAlignment = Alignment.Center) { BasicText(initial, style = palette.title) }
}
