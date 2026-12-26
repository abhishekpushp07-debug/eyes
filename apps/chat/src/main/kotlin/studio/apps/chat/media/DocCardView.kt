package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.engine.query.documentPreview
import studio.engine.world.Item
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.phone.plugin.AppPluginHost

private const val CARD_WIDTH = 276
private const val ONE_PAGE = 1
private const val SINGLE_LINE = 1
private const val SNIPPET = 2
private const val MIN_CLUSTERS = 1
private const val NO_CACHE = 0
private const val HALF = 2
private const val FAINT = 0.78f

@Composable
internal fun liveDocument(
    host: AppPluginHost,
    page: PhotoPage,
    name: String,
) {
    val item = page.item as? Item.Bubble ?: return messageDocument(name, host.lex)
    val active = host.chatPlayback() ?: return messageDocument(name, host.lex)
    val state = active.session.state.collectAsState()
    val typed by remember(active, page) {
        derivedStateOf {
            val frame = state.value
            if (active.owns(frame) && frame.allowsMedia()) frame.view.documentPreview(page.thread, item) else null
        }
    }
    val preview = typed ?: return messageDocument(name, host.lex)
    val kind = host.lex.text(LexKeys.CHAT_DOCUMENT)
    val document = DocCard(name.ifBlank { kind }, preview.pageCount, kind, preview.firstLines)
    val render = (host.services as? ChatServices)?.pagePreview
    key(active, page, document, preview.template) {
        if (render == null) {
            docCardView(document)
        } else {
            mountedDocument(document, Modifier, null) {
                render(preview.template, preview.firstLines)
            }
        }
    }
}

@Composable
internal fun messageDocument(
    name: String,
    words: Lexicon,
) {
    val kind = words.text(LexKeys.CHAT_DOCUMENT)
    docCardView(DocCard(name.ifBlank { kind }, ONE_PAGE, kind))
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
    page: (@Composable () -> Unit)? = null,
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
        documentName(document, MediaTokens.title.copy(color = palette.ink))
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
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { documentPanel(document, page) }
        }
    }
}

/** The card keeps its single line and suffix. The viewer and accessibility node keep the whole filename. */
@Composable
private fun documentName(
    document: DocCard,
    style: TextStyle,
) {
    val measurer = rememberTextMeasurer(cacheSize = NO_CACHE)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        val label = remember(document, style, width, measurer) { measurer.fileLabel(document, style, width) }
        BasicText(
            label,
            Modifier.fillMaxWidth().semantics { text = AnnotatedString(document.fileName) },
            style = style,
            maxLines = SINGLE_LINE,
        )
    }
}

private fun TextMeasurer.fileLabel(
    document: DocCard,
    style: TextStyle,
    width: Int,
): String {
    val limits = Constraints(maxWidth = width)

    fun fits(value: String) = !measure(value, style, maxLines = SINGLE_LINE, constraints = limits).hasVisualOverflow

    val name = document.fileName.replace('\r', ' ').replace('\n', ' ')
    if (fits(name)) return name
    val single = document.copy(fileName = name)
    var low = MIN_CLUSTERS
    var high = Graphemes.count(name)
    while (low < high) {
        val middle = high - (high - low) / HALF
        if (fits(single.label(middle))) low = middle else high = middle.dec()
    }
    return single.label(low)
}

@Composable
internal fun documentPanel(
    document: DocCard,
    page: (@Composable () -> Unit)? = null,
) {
    val palette = LocalMediaPalette.current
    val panel = Modifier.fillMaxWidth().background(palette.surface, MediaTokens.rounded)
    Column(panel.verticalScroll(rememberScrollState()).padding(MediaTokens.inset)) {
        mediaText(document.fileName, style = MediaTokens.title)
        if (page != null) {
            page()
        } else {
            document.typedPreview?.takeIf { it.isNotBlank() }?.let { text ->
                mediaText(text, Modifier.padding(top = MediaTokens.inset))
            }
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
