package studio.apps.files.doc

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import studio.apps.files.evidenceButton
import studio.apps.files.fileActionButton
import studio.apps.files.paper.LiftWord
import studio.apps.files.readerColumn
import studio.apps.files.withRowChoice
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.paper.MachineText
import studio.ui.phone.paper.TypedLine
import studio.ui.phone.plugin.LocalArgumentLinks

internal class DocumentActions(
    val save: ((Target.Line) -> Unit)?,
    val answer: ((Target) -> Unit)? = null,
    val acceptsLine: Boolean = true,
    val saved: ImmutableSet<Int> = persistentSetOf(),
    val lift: ((Int) -> Unit)? = null,
)

internal fun Iterable<Target.Line>.savedLines(file: AssetId): ImmutableSet<Int> {
    val numbers = persistentSetOf<Int>().builder()
    for (line in this) {
        if (line.file == file) numbers.add(line.number)
    }
    return numbers.build()
}

internal class DocumentLocation(
    val line: Int,
    val search: String,
)

// Returning to a line must not revive the previous opening's actions.
private class LineSelection(
    val number: Int,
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
    var selection by remember(viewer) { mutableStateOf(viewer.selected?.let(::LineSelection)) }
    val list =
        rememberLazyListState(starts.pageOf(location?.line).coerceIn(FIRST, pages.lastIndex.coerceAtLeast(FIRST)))
    val position = remember(viewer, list) { DocumentPosition(list) }
    // The next place of a search may stand on a page that is not drawn yet.
    LaunchedEffect(list, location?.line) { location?.let { list.scrollToItem(starts.pageOf(it.line)) } }
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        selection?.let { owner ->
            key(owner) { lineActions(viewer, actions, position.bar) { selection === owner } }
        }
        LazyColumn(Modifier.padding(Studio.dimens.space12).then(position.viewport), state = list) {
            itemsIndexed(pages) { pageIndex, page ->
                pageLayer(page) { line, style, viewport ->
                    val number = starts[pageIndex] + line.index.inc()
                    val hit = location?.takeIf { it.line == number }?.search
                    val selected = if (selection?.number == number) position else null
                    viewport.fileLine(line, page.machine, style, selected, hit) {
                        if (viewer.select(pageIndex.inc(), line.index.inc())) {
                            position.select(it)
                            selection = LineSelection(number)
                        }
                    }
                }
                pageFooter(pageIndex.inc(), pages.size, actions.lift)
            }
        }
    }
}

@Composable
private fun pageFooter(
    page: Int,
    count: Int,
    lift: ((Int) -> Unit)?,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
        Studio.lexicon.text(
            LexKeys.FILES_PAGE,
            "page" to page.toString(),
            "count" to count.toString(),
        ),
        Modifier.padding(vertical = Studio.dimens.space12),
        Studio.type.meta,
        Studio.colors.onSurfaceMedium,
    )
    lift?.let { LiftWord { it(page.dec()) } }
}

private fun List<Int>.pageOf(line: Int?): Int = if (line == null) FIRST else indexOfLast { it < line }

@Composable
private fun lineActions(
    viewer: DocViewer<AssetId>,
    actions: DocumentActions,
    toolbar: Modifier,
    current: () -> Boolean,
) {
    val line = checkNotNull(viewer.answer(Target::Line, null))
    Row(toolbar.fillMaxWidth().background(Studio.colors.surface2)) {
        if (line.number !in actions.saved) {
            actions.save?.let { save ->
                fileActionButton(Studio.lexicon.text(LexKeys.EVIDENCE_SAVE), current) { save(line) }
            }
        }
        val preview = checkNotNull(viewer.answer(null) { it })
        val answer =
            actions.answer?.let { use ->
                {
                    if (current()) {
                        use(if (actions.acceptsLine) line else Target.Text(Fold.normalize(preview)))
                    }
                }
            }
        evidenceButton(LocalArgumentLinks.current?.offer(line), answer, preview, current)
    }
}

@Composable
private fun pageLayer(
    page: TypedPage,
    content: @Composable (DocumentLine, TextStyle, DocumentViewport) -> Unit,
) {
    var size by remember(page) { mutableStateOf(IntSize.Zero) }
    val viewport = remember(page, size) { DocumentViewport(size) }
    val zoom = viewport.zoom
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
            .then(viewport.taps)
            .transformable(gesture, canPan = { zoom.layer.scale > FIT })
            .graphicsLayer {
                scaleX = zoom.layer.scale
                scaleY = zoom.layer.scale
                translationX = zoom.layer.offset.x
                translationY = zoom.layer.offset.y
            },
    ) {
        page.drawTypedPage(Studio.colors.paper, Studio.colors.onPaper, paperSize = page.readerPaper()) { line, style ->
            val writing =
                if (page.face == DocumentFace.SERIF) {
                    style.copy(fontStyle = FontStyle.Italic)
                } else {
                    style
                }
            content(line, writing, viewport)
        }
    }
}

@Suppress("LongParameterList") // One call, and each of them is a different thing.
@Composable
private fun DocumentViewport.fileLine(
    line: DocumentLine,
    machine: MachineText,
    style: TextStyle,
    position: DocumentPosition?,
    hit: String?,
    select: (LayoutCoordinates?) -> Unit,
) {
    val accent = Studio.colors.accent.copy(alpha = MARKER)
    val content = remember(line, hit, accent) { line.highlighted(hit, accent) }
    val rule = Studio.colors.onPaper.copy(alpha = RULE)
    var placed by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val chosen = position != null
    if (position != null) DisposableEffect(position) { onDispose { position.release(placed) } }
    withRowChoice({ select(placed) }) { choose ->
        val press = { choose(false) }
        TypedLine(
            content.text,
            machine,
            style,
            searchHit(hit)
                .onPlaced {
                    placed = it
                    position?.select(it)
                }.fillMaxWidth()
                .drawBehind {
                    if (chosen) drawRect(accent)
                    if (style.fontStyle == FontStyle.Italic) {
                        drawLine(rule, Offset(FIRST.toFloat(), size.height), Offset(size.width, size.height))
                    }
                }.semantics {
                    onClick(action = press)
                    onLongClick(action = press)
                }.combinedClickable(
                    onClick = { if (!press()) return@combinedClickable },
                    onLongClick = { if (!press()) return@combinedClickable },
                    onDoubleClick = ::doubleTap,
                ).semantics {
                    this[DocumentLineIndex] = line.index
                    this[DocumentLineText] = line.text
                    selected = chosen
                },
            content.spanStyles,
        )
    }
}

private val segment = Regex("""\S+""")

/** Keep the source glyphs and graphemes, even when typed terms differ in case, accents or punctuation. */
internal fun DocumentLine.highlighted(
    query: String?,
    accent: Color,
) = buildAnnotatedString {
    append(prefix)
    append(text)
    if (query.isNullOrBlank()) return@buildAnnotatedString
    val style = SpanStyle(background = accent)
    val terms = Fold.tokens(query)
    if (terms.isEmpty()) return@buildAnnotatedString
    for (part in segment.findAll(text)) {
        val matches = Fold.tokens(part.value).any { it in terms || it.startsWith(terms.last()) }
        if (matches) addStyle(style, prefix.length + part.range.first, prefix.length + part.range.last.inc())
    }
}

private const val FIRST = 0
private const val HALF = 2f
private const val FIT = 1f
private const val MARKER = .35f
private const val RULE = .20f
