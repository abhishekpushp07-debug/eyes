package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Body

private const val CARD_WIDTH = 276
private const val ONE_PAGE = 1
private const val SINGLE_LINE = 1
private const val SNIPPET = 2
private const val FAINT = 0.78f

@Composable
internal fun messageDocument(
    document: Body.Doc,
    words: Lexicon,
) {
    val kind = words.text(LexKeys.CHAT_DOCUMENT)
    docCardView(DocCard(document.name.ifBlank { kind }, ONE_PAGE, kind))
}

@Composable
internal fun docCardView(
    document: DocCard,
    modifier: Modifier = Modifier,
    viewer: ((DocCard) -> Unit)? = null,
) {
    key(document, viewer) {
        mountedDocument(document, modifier, viewer)
    }
}

@Composable
private fun mountedDocument(
    document: DocCard,
    modifier: Modifier,
    viewer: ((DocCard) -> Unit)?,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val palette = LocalMediaPalette.current
    val container =
        modifier
            .width(CARD_WIDTH.dp)
            .background(palette.surface, MediaTokens.rounded)
            .mediaAction { document.open(viewer) { sheet = it } }
            .padding(MediaTokens.inset)
    Column(container) {
        BasicText(
            document.fileName,
            Modifier.fillMaxWidth(),
            style = MediaTokens.title.copy(color = palette.ink),
            maxLines = SINGLE_LINE,
            overflow = TextOverflow.MiddleEllipsis,
        )
        mediaText(fileDescription(document), style = MediaTokens.detail, color = palette.muted)
        val preview = document.preview
        if (preview.isNotEmpty()) {
            mediaText(
                preview.joinToString("\n"),
                style = MediaTokens.detail,
                color = palette.muted.copy(alpha = FAINT),
                maxLines = SNIPPET,
            )
        }
    }
    if (sheet != null) {
        Dialog(onDismissRequest = { sheet = null }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { documentPanel(document) }
        }
    }
}

@Composable
internal fun documentPanel(document: DocCard) {
    val palette = LocalMediaPalette.current
    val panel = Modifier.fillMaxWidth().background(palette.surface, MediaTokens.rounded)
    Column(panel.verticalScroll(rememberScrollState()).padding(MediaTokens.inset)) {
        mediaText(document.fileName, style = MediaTokens.title)
        document.typedPreview?.takeIf { it.isNotBlank() }?.let { text ->
            mediaText(text, Modifier.padding(top = MediaTokens.inset))
        }
    }
}

@Composable
private fun fileDescription(document: DocCard): String {
    val words = LocalMediaWords.current
    val key = if (document.pages == ONE_PAGE) LexKeys.MEDIA_ONE_PAGE else LexKeys.MEDIA_PAGES
    val pages = words.text(key, "count" to document.pages.toString())
    return words.text(LexKeys.MEDIA_FILE_DETAIL, "pages" to pages, "kind" to document.kind)
}
