// Shared sample dimensions and colors are independent of title data.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import studio.apps.chat.list.RowPalette
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.ThreadRowData
import studio.kernel.ThreadId
import studio.script.model.ThreadKind

internal fun ComposeView.chatNodes(): List<SemanticsNode> {
    val owner = getChildAt(0) as RootForTest
    owner.measureAndLayoutForTest()
    val results = mutableListOf<SemanticsNode>()

    fun collect(node: SemanticsNode) {
        results.add(node)
        node.children.forEach(::collect)
    }
    collect(owner.semanticsOwner.rootSemanticsNode)
    return results
}

internal fun SemanticsNode.chatLabel(): String? =
    config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()

internal fun ComposeView.chatTexts(): List<String> =
    chatNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

internal fun sampleRow(index: Int): ThreadRowData =
    ThreadRowData(
        ThreadLabel(ThreadId("row-$index"), ThreadKind.CHAT, "Contact $index"),
        "Preview $index",
        "08:30",
        0,
    )

internal fun sampleStyle(dark: Boolean = false): RowStyle {
    val ink = if (dark) Color.White else Color(0xFF172035)
    val sub = if (dark) Color(0xFFB6C0C8) else Color(0xFF47586B)
    val accent = if (dark) Color(0xFF70DEBD) else Color(0xFF006A54)
    val title = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 21.sp)
    val detail = TextStyle(color = sub, fontSize = 14.sp, lineHeight = 19.sp)
    val meta = TextStyle(color = sub, fontSize = 12.sp, lineHeight = 16.sp)
    val contrast = if (dark) Color.Black else Color.White
    return RowStyle(
        RowPalette(title, detail, meta, accent, contrast),
        avatar = { label ->
            val shape = Modifier.fillMaxSize().background(Color(0xFF41627A))
            Box(shape, contentAlignment = Alignment.Center) {
                BasicText(label.title.take(1), style = title.copy(color = Color.White))
            }
        },
        typing = "typing…",
        describe = { row, preview -> "${row.label.title}, $preview, ${row.unread} unread" },
    )
}
