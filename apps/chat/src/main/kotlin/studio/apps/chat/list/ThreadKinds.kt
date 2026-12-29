package studio.apps.chat.list

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.script.model.ThreadKind
import studio.ui.phone.plugin.maskedNumber

private const val NONE = 0
private const val SMS_CORNER = 8
private const val HEAD = 0.17f
private const val FACE_Y = 0.35f
private const val BORDER = 0.14f
private const val NECK = 0.58f
private const val SHOULDERS = 0.72f
private const val BODY = 0.64f

internal class ThreadKinds(
    private val groupPreview: (String, String) -> String,
    private val archiveTitle: (String) -> String,
) {
    fun decorate(
        row: ThreadRowData,
        sender: String?,
    ): ThreadRowData =
        when (row.label.kind) {
            ThreadKind.GROUP -> {
                val first = sender?.trim()?.takeWhile { !it.isWhitespace() }
                if (first.isNullOrEmpty()) row else row.copy(preview = groupPreview(first, row.preview))
            }

            ThreadKind.UNKNOWN_NUMBER -> {
                row.copy(label = row.label.copy(title = maskedNumber(row.label.title), avatar = null))
            }

            ThreadKind.ARCHIVE -> {
                row.copy(label = row.label.copy(title = archiveTitle(row.label.title)), unread = NONE, receipt = null)
            }

            ThreadKind.SMS, ThreadKind.CHAT, ThreadKind.APP, ThreadKind.CALL -> {
                row
            }
        }

    fun style(
        kind: ThreadKind,
        base: RowStyle,
        messagesAccent: Color,
    ): RowStyle {
        val avatar = if (kind == ThreadKind.UNKNOWN_NUMBER) neutral(base.palette.detail.color) else base.avatar
        val sms = kind == ThreadKind.SMS
        val shape = if (sms) RoundedCornerShape(SMS_CORNER.dp) else CircleShape
        val palette = if (sms) base.palette.copy(accent = messagesAccent) else base.palette
        return RowStyle(palette, avatar, base.typing, base.describe, shape)
    }

    private fun neutral(color: Color): @Composable (ThreadLabel) -> Unit =
        {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(color, size.width * HEAD, Offset(center.x, size.height * FACE_Y))
                drawOval(
                    color,
                    Offset(size.width * BORDER, size.height * NECK),
                    Size(size.width * SHOULDERS, size.height * BODY),
                )
            }
        }
}
