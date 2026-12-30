package studio.apps.files.doc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import studio.ui.phone.paper.MachineText
import studio.ui.phone.paper.TypedLine
import kotlin.math.roundToInt

internal val DocumentLineIndex = SemanticsPropertyKey<Int>("DocumentLineIndex")
internal val DocumentLineText = SemanticsPropertyKey<String>("DocumentLineText")

/** A machine turns the roller by the same step after every line, also between two paragraphs. */
private val EVEN = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private const val TOP_LEFT = 0f
private const val NORMAL = 1f
private const val MAXIMUM = 3f
private const val TEXT_SCALE = 0.032f
private const val FIRST = 0
private const val FOOTER = 1

@Composable
internal fun typedPageView(
    page: TypedPage,
    paper: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    zoom: Float = NORMAL,
) {
    page.drawTypedPage(paper, ink, page.paperSize(modifier), zoom) { line, style ->
        selectableLine(line, page.machine, style)
    }
}

// Preserve A4 dimensions on ordinary pages. Long text continues in the same list and logical page.
internal fun TypedPage.readerPaper(): Modifier {
    if (excerpt) return paperSize()
    return Modifier.fillMaxWidth().layout { measurable, limits ->
        val paper = limits.constrainHeight((limits.maxWidth / TypedPage.ASPECT).roundToInt())
        val sheet = measurable.measure(limits.copy(minHeight = paper))
        layout(sheet.width, sheet.height) { sheet.place(FIRST, FIRST) }
    }
}

// Excerpts use only their text height. Previews and comparisons keep the fixed paper outline.
private fun TypedPage.paperSize(modifier: Modifier = Modifier): Modifier =
    if (excerpt) modifier.fillMaxWidth() else modifier.fillMaxWidth().aspectRatio(TypedPage.ASPECT)

@Composable
internal fun TypedPage.drawTypedPage(
    paper: Color,
    ink: Color,
    paperSize: Modifier = paperSize(),
    zoom: Float = NORMAL,
    lineContent: @Composable (DocumentLine, TextStyle) -> Unit,
) {
    val page = this
    val visibleZoom = if (zoom.isFinite()) zoom.coerceIn(NORMAL, MAXIMUM) else NORMAL
    val layer =
        paperSize.graphicsLayer {
            transformOrigin = TransformOrigin(TOP_LEFT, TOP_LEFT)
            scaleX = visibleZoom
            scaleY = visibleZoom
            clip = true
        }
    BoxWithConstraints(layer.background(paper)) {
        val margins = page.margins
        val typeSize = maxWidth * TEXT_SCALE
        val size = with(LocalDensity.current) { typeSize.toSp() }
        val style = page.typing(ink, size)
        val height = if (page.excerpt) maxWidth else minHeight
        val inset =
            Modifier.padding(
                start = maxWidth * margins.left,
                end = maxWidth * margins.right,
                top = height * margins.top,
                bottom = height * margins.bottom,
            )
        val hasFooter = !page.excerpt && page.template.footerLine
        val footer = if (!constraints.hasBoundedHeight && hasFooter) FOOTER.dp else FIRST.dp
        Column(inset.padding(bottom = footer)) { pageBody(page, style, typeSize, lineContent) }
        if (hasFooter) {
            Spacer(
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(inset)
                    .fillMaxWidth()
                    .height(FOOTER.dp)
                    .background(ink),
            )
        }
    }
}

private fun TypedPage.typing(
    ink: Color,
    size: TextUnit,
): TextStyle =
    TextStyle(
        color = ink,
        fontFamily = if (face == DocumentFace.SERIF) FontFamily.Serif else FontFamily.Monospace,
        fontSize = size,
        lineHeight = size * leading,
        lineHeightStyle = machine.leading?.let { EVEN },
    )

@Composable
private fun selectableLine(
    line: DocumentLine,
    machine: MachineText,
    style: TextStyle,
) {
    SelectionContainer {
        TypedLine(
            line.prefix + line.text,
            machine,
            style,
            Modifier.fillMaxWidth().semantics {
                this[DocumentLineIndex] = line.index
                this[DocumentLineText] = line.text
            },
        )
    }
}

@Composable
private fun pageBody(
    page: TypedPage,
    style: TextStyle,
    typeSize: Dp,
    lineContent: @Composable (DocumentLine, TextStyle) -> Unit,
) {
    page.template.header?.let { title ->
        BasicText(title, style = style.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(typeSize))
    }
    for (line in page.lines) {
        if (line.index != FIRST && line.prefix.isNotEmpty()) Spacer(Modifier.height(typeSize))
        lineContent(line, style)
    }
}
