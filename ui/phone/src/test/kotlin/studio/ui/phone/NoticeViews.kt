// Geometry and colors below are explicit rendering samples for the composable tests.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.kernel.StoryInstant
import studio.ui.phone.lock.LockHeading
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticePalette
import studio.ui.phone.notify.NoticeStyle

internal fun SemanticsNode.noticeDescription(): String? =
    config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()

// The incoming banner has no semantics while transparent. Advance only the UI clock, never retry a click.
internal fun ComposeView.awaitNoticeFrom(sender: String): SemanticsNode {
    val pill = "New message from $sender"
    for (frame in 0..NOTICE_FRAMES) {
        if (frame > 0) settleShell(1)
        val matches =
            shellNodes().filter {
                val description = it.noticeDescription()
                description == pill || description?.substringBefore(',') == sender
            }
        if (matches.isNotEmpty()) return matches.single()
    }
    error("Missing notice from $sender after $NOTICE_FRAMES frames")
}

// The reduced fade takes 100 ms. Eight 16 ms frames include its initial zero-progress frame.
private const val NOTICE_FRAMES = 8

internal fun noticeStyle(
    dark: Boolean,
    description: (Arrival<String>) -> String = { "${it.sender}, ${it.preview}, opens chat" },
): NoticeStyle<String> {
    val ink = if (dark) Color.White else Color(0xFF172035)
    val detail = if (dark) Color(0xFFD8DAE0) else Color(0xFF324257)
    val surface = if (dark) Color(0xF0222936) else Color(0xF2FAFCFF)
    val title = TextStyle(color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(color = detail, fontSize = 14.sp, lineHeight = 20.sp)
    val palette = NoticePalette(surface, title, body, title)
    return NoticeStyle(
        palette = palette,
        icon = { row ->
            Box(Modifier.size(36.dp).background(Color(0xFF36596E), CircleShape), contentAlignment = Alignment.Center) {
                BasicText(row.sender.take(1), style = title.copy(color = Color.White))
            }
        },
        description = description,
    )
}

internal fun lockStyle(dark: Boolean): LockStyle<String> =
    LockStyle(
        noticeStyle(dark),
        LockHeading(
            TextStyle(color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light),
            TextStyle(color = Color.White, fontSize = 16.sp),
        ),
        0,
        wallpaper = {
            val background = if (dark) Color(0xFF253045) else Color(0xFF557789)
            Box(Modifier.fillMaxSize().background(background))
        },
    )

internal fun lockSample(
    minute: Long,
    counts: List<Int>,
): LockScreen<String> {
    val rows =
        counts.mapIndexed { index, count ->
            val row = Arrival(10L - index, "context-$index", "Contact $index", "A short preview")
            NoticeGroup(row, count)
        }
    return LockScreen(StoryInstant(minute), rows)
}
