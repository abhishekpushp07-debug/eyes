package studio.ui.phone.lock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import studio.ui.phone.notify.NoticeGroup

private const val EARLIER = 0.66f
private const val SINGLE = 1

@Composable
internal fun <C : Any> recapSurface(
    recap: Recap<C>,
    style: LockStyle<C>,
    earlierLabel: String,
    resume: () -> Unit,
) {
    val rows =
        recap.rows.map { item ->
            val notice = item.row
            val text = if (item.earlier) "$earlierLabel · ${notice.preview}" else notice.preview
            NoticeGroup(notice.copy(preview = text), SINGLE)
        }
    lockSurface(
        LockScreen(recap.minute, rows),
        style,
        decorate = { seq ->
            if (recap.rows.any { it.earlier && it.row.seq == seq }) Modifier.alpha(EARLIER) else Modifier
        },
    ) { resume() }
}
