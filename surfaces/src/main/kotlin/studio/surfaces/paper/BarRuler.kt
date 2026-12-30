package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.kernel.Graphemes
import studio.script.model.story.PaperBar
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.paper.MachineText
import studio.ui.phone.paper.TypedLine
import studio.ui.phone.paper.inkBoxes
import studio.ui.phone.paper.pen
import studio.ui.phone.paper.range
import kotlin.math.roundToInt

/** The bars of one line, the one that is touched, and the word that lies over it. */
@Immutable
internal class BarsOnLine(
    val bars: List<PaperBar>,
    val chosen: String?,
    val word: String?,
)

/** The paper a line is on. With two of them each has its [name] said, and the [later] one is darker. */
@Immutable
internal class BarSheet(
    val name: String? = null,
    private val later: Boolean = false,
) {
    val alone: Boolean get() = name == null

    fun tell(text: String): String = if (name == null) text else "$name. $text"

    @Composable
    fun lay(): Modifier {
        val shade = Studio.colors.onPaper.copy(alpha = if (later) COPY else NONE)
        return Modifier.fillMaxWidth().background(Studio.colors.paper).background(shade)
    }
}

/** A line of the paper, large enough for a finger. */
@Composable
internal fun barLine(
    line: String,
    laid: BarsOnLine,
    sheet: BarSheet,
    mark: @Composable (PaperBar) -> Modifier = { Modifier },
    touch: (PaperBar) -> Unit,
) {
    val style = TextStyle(Studio.colors.onPaper, SIZE.sp, fontFamily = FontFamily.Monospace, lineHeight = LEADING.sp)
    val machine = remember { MachineText() }
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val edge = with(LocalDensity.current) { Offset(SIDE.dp.toPx(), PAD.dp.toPx()) }
    val touchable = laid.bars.isNotEmpty()
    Box(
        sheet
            .lay()
            .heightIn(min = if (touchable) TOUCH.dp else Dp.Unspecified)
            .semantics(mergeDescendants = !sheet.alone) { sheet.name?.let { contentDescription = it } },
    ) {
        TypedLine(line, machine, style, Modifier.padding(horizontal = SIDE.dp, vertical = PAD.dp)) { layout = it }
        for (bar in laid.bars) {
            val here = bar.id == laid.chosen
            val rows = { layout?.inkBoxes(bar.range()).orEmpty().map { it.translate(edge) } }
            // The row where a bar begins is there at once and speaks for it. A row it breaks into can only be touched.
            for (row in FIRST until maxOf(rows().size, ROW)) {
                val name = sheet.tell(bar.told()).takeIf { row == FIRST }
                barTouch(name, Modifier.over(TOUCH.dp) { rows().getOrNull(row) }.then(mark(bar)), here) { touch(bar) }
            }
            if (!here) continue
            val cells = {
                layout
                    ?.let { line ->
                        bar.cells().flatMap(line::inkBoxes)
                    }.orEmpty()
                    .map { it.translate(edge) }
            }
            barRuler(rows, cells, laid.word, style)
        }
    }
}

private fun PaperBar.cells(): List<TextRange> = List(letters) { TextRange(start + it, start + it + ROW) }

/** Lies on [box], which the line above has just laid out. It is asked for while measuring, so nothing comes a frame late. */
private fun Modifier.over(
    least: Dp,
    box: () -> Rect?,
): Modifier =
    layout { measurable, _ ->
        val ink = box() ?: return@layout layout(FIRST, FIRST) { }
        val width = maxOf(ink.width, least.toPx()).roundToInt()
        val height = maxOf(ink.height, least.toPx()).roundToInt()
        val body = measurable.measure(Constraints.fixed(width, height))
        val left = (ink.center.x - width * HALF).roundToInt()
        val top = (ink.center.y - height * HALF).roundToInt()
        layout(maxOf(left + width, FIRST), maxOf(top + height, FIRST)) { body.place(left, top) }
    }

@Composable
private fun PaperBar.told(): String = Studio.lexicon.text(P59Words.COVERED, "count" to "$letters")

/** A finger needs more room than a black bar has. */
@Composable
private fun barTouch(
    name: String?,
    place: Modifier,
    here: Boolean,
    touch: () -> Unit,
) {
    Box(
        place
            .then(if (name == null) Modifier.clearAndSetSemantics { } else Modifier)
            .semantics {
                contentDescription = name.orEmpty()
                selected = here
            }.clickable(role = Role.Button, onClick = touch),
    )
}

/**
 * The bar in letters. Laid over it, a word stands out behind the ink or leaves black at the end: nobody has to say it.
 * It is light on the ink of the [rows] and dark wherever it leaves it. Each letter has its own of the [cells].
 */
@Composable
private fun BoxScope.barRuler(
    rows: () -> List<Rect>,
    cells: () -> List<Rect>,
    word: String?,
    style: TextStyle,
) {
    val measurer = rememberTextMeasurer()
    val pen = Studio.colors.pen
    val paper = Studio.colors.paper
    val letters =
        remember(word, style, measurer) {
            Graphemes.split(word.orEmpty().trim()).map { measurer.measure(it, style, softWrap = false) }
        }
    Box(
        Modifier.matchParentSize().drawWithCache {
            val places = cells()
            val ink = Path().apply { for (row in rows()) addRect(row) }
            onDrawBehind {
                if (places.isEmpty()) return@onDrawBehind
                clipPath(ink) { typed(letters, places, paper) }
                clipPath(ink, ClipOp.Difference) { typed(letters, places, pen) }
                marks(places, pen)
            }
        },
    )
}

/** A machine gives every letter the same room, also those of a script that has wide and narrow ones. */
private fun DrawScope.typed(
    letters: List<TextLayoutResult>,
    cells: List<Rect>,
    color: Color,
) {
    for (index in letters.indices) {
        val letter = letters[index]
        val last = minOf(index, cells.lastIndex)
        val cell = cells[last]
        withTransform({
            translate(cell.left + (index - last) * cell.width, cell.top + (cell.height - letter.size.height) * HALF)
            scale(cell.width / maxOf(letter.getLineRight(FIRST), UNIT), UNIT, Offset.Zero)
        }) { drawText(letter, color) }
    }
}

/** A long mark where the bar begins and where it ends, a short one between two letters. */
private fun DrawScope.marks(
    cells: List<Rect>,
    pen: Color,
) {
    for (index in cells.indices) {
        val cell = cells[index]
        mark(cell.left, cell.bottom, if (index == FIRST) LONG else SHORT, pen)
        val end = index == cells.lastIndex
        if (end || cells[index + ROW].top != cell.top) mark(cell.right, cell.bottom, if (end) LONG else SHORT, pen)
    }
}

private fun DrawScope.mark(
    x: Float,
    y: Float,
    tall: Int,
    pen: Color,
) = drawLine(pen, Offset(x, y), Offset(x, y + tall.dp.toPx()), PEN.dp.toPx())

private const val FIRST = 0
private const val ROW = 1
private const val NONE = 0f
private const val SIZE = 17
private const val LEADING = 28
private const val SIDE = 12

/** With this room above and below, a line with a bar is exactly as high as a finger needs. */
private const val PAD = 10
private const val HALF = 0.5f
private const val UNIT = 1f
private const val TOUCH = 48
private const val COPY = 0.07f
private const val LONG = 7
private const val SHORT = 4
private const val PEN = 1
