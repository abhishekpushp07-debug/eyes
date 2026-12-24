package studio.apps.files.doc

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.ImmutableList
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.media.ZoomState

internal class DocumentActions(
    val save: ((Target.Line) -> Unit)?,
    val answer: ((Target) -> Unit)? = null,
    val acceptsLine: Boolean = true,
)

internal class DocumentLocation(
    val line: Int,
    val search: String,
)

/** One-based line addresses do not depend on line wrapping, selection or pinch scale. */
@Composable
internal fun documentScreen(
    file: AssetId,
    pages: ImmutableList<TypedPage>,
    actions: DocumentActions,
    location: DocumentLocation? = null,
    initialSelection: Int? = null,
) {
    val starts = remember(pages) { pages.runningFold(FIRST) { count, page -> count + page.lines.size } }
    val viewer =
        remember(file, pages) {
            DocViewer(file, pages.map { page -> page.lines.map { it.text } }).apply {
                val page = starts.pageOf(initialSelection)
                if (initialSelection != null &&
                    page in pages.indices
                ) {
                    select(page.inc(), initialSelection - starts[page])
                }
            }
        }
    var selection by remember(viewer) { mutableStateOf(viewer.selected) }
    val list =
        rememberLazyListState(starts.pageOf(location?.line).coerceIn(FIRST, pages.lastIndex.coerceAtLeast(FIRST)))
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        if (selection != null) lineActions(viewer, actions)
        LazyColumn(Modifier.padding(Studio.dimens.space12), state = list) {
            itemsIndexed(pages) { pageIndex, page ->
                pageLayer(page) { line, style, zoom ->
                    val number = starts[pageIndex] + line.index.inc()
                    val hit = location?.takeIf { it.line == number }?.search
                    zoom.fileLine(line, style, selection == number, hit) {
                        if (viewer.select(pageIndex.inc(), line.index.inc())) selection = viewer.selected
                    }
                }
                Text(
                    Studio.lexicon.text(
                        LexKeys.FILES_PAGE,
                        "page" to pageIndex.inc().toString(),
                        "count" to pages.size.toString(),
                    ),
                    Modifier.padding(vertical = Studio.dimens.space12),
                    Studio.type.meta,
                    Studio.colors.onSurfaceMedium,
                )
            }
        }
    }
}

private fun List<Int>.pageOf(line: Int?): Int = if (line == null) FIRST else indexOfLast { it < line }

@Composable
private fun lineActions(
    viewer: DocViewer<AssetId>,
    actions: DocumentActions,
) {
    val line = checkNotNull(viewer.answer(Target::Line, null))
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
        actions.save?.let { save -> QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_SAVE), { save(line) }) }
        actions.answer?.let { use ->
            QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), {
                if (actions.acceptsLine) {
                    use(
                        line,
                    )
                } else {
                    use(checkNotNull(viewer.answer(null) { Target.Text(Fold.normalize(it)) }))
                }
            })
        }
    }
}

@Composable
private fun pageLayer(
    page: TypedPage,
    content: @Composable (DocumentLine, TextStyle, ZoomState) -> Unit,
) {
    var size by remember(page) { mutableStateOf(IntSize.Zero) }
    val zoom = remember(page, size) { ZoomState(size, size) }
    val gesture =
        rememberTransformableState { centroid, factor, pan, _ ->
            if (factor != FIT || zoom.layer.scale > FIT) {
                val center = if (centroid.isSpecified) centroid else Offset(size.width / HALF, size.height / HALF)
                zoom.onGesture(center, pan, factor)
            }
        }
    Box(
        Modifier
            .clipToBounds()
            .onSizeChanged { size = it }
            .transformable(gesture, canPan = { zoom.layer.scale > FIT })
            .graphicsLayer {
                scaleX = zoom.layer.scale
                scaleY = zoom.layer.scale
                translationX = zoom.layer.offset.x
                translationY = zoom.layer.offset.y
            },
    ) {
        typedPageView(page, Studio.colors.paper, Studio.colors.onPaper) { line, style ->
            val writing =
                if (page.template.face ==
                    DocumentFace.SERIF
                ) {
                    style.copy(fontStyle = FontStyle.Italic)
                } else {
                    style
                }
            content(line, writing, zoom)
        }
    }
}

@Composable
private fun ZoomState.fileLine(
    line: DocumentLine,
    style: TextStyle,
    chosen: Boolean,
    hit: String?,
    select: () -> Unit,
) {
    val accent = Studio.colors.accent.copy(alpha = MARKER)
    val content =
        buildAnnotatedString {
            append(line.prefix)
            append(line.text)
            if (!hit.isNullOrBlank()) {
                val start = line.text.indexOf(hit, ignoreCase = true)
                if (start >= FIRST) {
                    val offset = start + line.prefix.length
                    addStyle(SpanStyle(background = accent), offset, offset + hit.length)
                }
            }
        }
    val rule = Studio.colors.onPaper.copy(alpha = RULE)
    BasicText(
        content,
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (chosen) drawRect(accent)
                if (style.fontStyle ==
                    FontStyle.Italic
                ) {
                    drawLine(rule, Offset(FIRST.toFloat(), size.height), Offset(size.width, size.height))
                }
            }.combinedClickable(
                onClick = select,
                onLongClick = select,
                onDoubleClick = { doubleTap(Offset(viewport.width / HALF, viewport.height / HALF)) },
            ).semantics {
                this[DocumentLineIndex] = line.index
                this[DocumentLineText] = line.text
                selected = chosen
            },
        style,
    )
}

private const val FIRST = 0
private const val HALF = 2f
private const val FIT = 1f
private const val MARKER = .35f
private const val RULE = .20f
