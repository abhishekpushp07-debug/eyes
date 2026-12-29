package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** A line of the paper, large enough for a finger. The [second] copy lies on a darker sheet. */
@Composable
internal fun barLine(
    line: String,
    laid: BarsOnLine,
    second: Boolean,
    touch: (PaperBar) -> Unit,
) {
    val ink = Studio.colors.onPaper
    val style = TextStyle(ink, SIZE.sp, fontFamily = FontFamily.Monospace, lineHeight = LEADING.sp)
    val machine = remember { MachineText() }
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val shade = if (second) COPY else NONE
    val edge = with(LocalDensity.current) { Offset(SIDE.dp.toPx(), PAD.dp.toPx()) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.paper)
            .background(ink.copy(alpha = shade)),
    ) {
        TypedLine(line, machine, style, Modifier.padding(horizontal = SIDE.dp, vertical = PAD.dp)) { layout = it }
        val shown = layout
        if (shown != null) {
            for (bar in laid.bars) {
                val here = bar.id == laid.chosen
                val box = shown.inkBoxes(bar.range()).firstOrNull()?.translate(edge) ?: continue
                barTouch(bar, box, here) { touch(bar) }
                if (here) barRuler(bar, box, laid.word, style)
            }
        }
    }
}

/** A finger needs more room than a black bar has. */
@Composable
private fun barTouch(
    bar: PaperBar,
    box: Rect,
    here: Boolean,
    touch: () -> Unit,
) {
    val name = Studio.lexicon.text(P59Words.COVERED, "count" to "${bar.letters}")
    val room =
        with(LocalDensity.current) { DpSize(maxOf(box.width.toDp(), TOUCH.dp), maxOf(box.height.toDp(), TOUCH.dp)) }
    Box(
        Modifier
            .offset { box.center.minus(Offset(room.width.toPx(), room.height.toPx()) * HALF).round() }
            .size(room)
            .semantics {
                contentDescription = name
                selected = here
            }.clickable(role = Role.Button, onClick = touch),
    )
}

/** The bar in letters. Laid over it, a word stands out behind the ink or leaves black at the end: nobody has to say it. */
@Composable
private fun barRuler(
    bar: PaperBar,
    box: Rect,
    word: String?,
    style: TextStyle,
) {
    val measurer = rememberTextMeasurer()
    val pen = Studio.colors.pen
    val paper = Studio.colors.paper
    val size = with(LocalDensity.current) { DpSize(box.width.toDp(), box.height.toDp()) }
    Box(
        Modifier.offset { box.topLeft.round() }.size(size).drawBehind {
            val cell = size.width.toPx() / bar.letters
            word?.trim()?.forEachIndexed { index, letter ->
                val color = if (index < bar.letters) paper else pen
                letter(measurer, "$letter", style.copy(color = color), index * cell)
            }
            for (step in FIRST..bar.letters) {
                val x = step * cell
                val tall = if (step == FIRST || step == bar.letters) LONG else SHORT
                drawLine(pen, Offset(x, this.size.height), Offset(x, this.size.height + tall.dp.toPx()), PEN.dp.toPx())
            }
        },
    )
}

private fun DrawScope.letter(
    measurer: TextMeasurer,
    letter: String,
    style: TextStyle,
    left: Float,
) {
    val drawn = measurer.measure(letter, style)
    drawText(drawn, topLeft = Offset(left, (size.height - drawn.size.height) * HALF))
}

private fun Offset.round(): IntOffset = IntOffset(x.roundToInt(), y.roundToInt())

private const val FIRST = 0
private const val NONE = 0f
private const val SIZE = 17
private const val LEADING = 28
private const val SIDE = 12

/** With this room above and below, a line with a bar is exactly as high as a finger needs. */
private const val PAD = 10
private const val HALF = 0.5f
private const val TOUCH = 48
private const val COPY = 0.07f
private const val LONG = 7
private const val SHORT = 4
private const val PEN = 1
