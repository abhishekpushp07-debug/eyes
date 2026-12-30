// Geometry and colors below are explicit rendering samples for the composable tests.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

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
