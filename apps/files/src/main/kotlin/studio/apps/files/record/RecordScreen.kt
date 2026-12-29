package studio.apps.files.record

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.kernel.StoryClock
import studio.script.model.story.RecordKind.Form
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.Dimens

private const val PLOT = 96
private const val TEXTS = 12
private const val DAY = 1_440
private const val SINGLE = 1
private const val HALF = 2f
private const val NOTHING = 0f
private const val GROUND = 1f
private const val FIRST = 0
private const val HEIGHT_PROBE = "0"

/**
 * A register drawn on the hours of its day, the way a phone would. It stands above the rows and says nothing they do not
 * say: a finger on it means the nearest row, and [pick] goes there. [chosen] are the rows that are chosen below.
 */
@Composable
internal fun recordScreen(
    hours: RecordHours,
    chosen: List<Int>,
    pick: (Int) -> Unit,
) {
    val said = Studio.lexicon.text(P58Words.DRAWN)
    val choose by rememberUpdatedState(pick)
    val pen = rememberPen()
    val finger =
        Modifier.pointerInput(hours) {
            detectTapGestures { hours.row(it.x / size.width, it.y / size.height)?.let(choose) }
        }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.surface0)
            .semantics { contentDescription = said }
            .padding(horizontal = Dimens.space16, vertical = Dimens.space12),
    ) {
        Canvas(Modifier.fillMaxWidth().height(pen.height(hours)).then(finger)) {
            choice(hours, chosen, pen.colors)
            when (hours.form) {
                Form.LINE -> level(hours, pen.colors)
                Form.BARS -> bars(hours, pen.colors)
                Form.BLOCKS -> blocks(hours, pen)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(pen.meta + Dimens.space4)) { clock(hours, pen) }
    }
}

/** What the drawing writes and colours with. */
private class Pen(
    private val measurer: TextMeasurer,
    val colors: ColorTokens,
    private val metaStyle: TextStyle,
    private val laneStyle: TextStyle,
    lineHeight: (TextLayoutResult) -> Dp,
) {
    val meta: Dp = lineHeight(measurer.measure(HEIGHT_PROBE, metaStyle))
    val label: Dp = lineHeight(measurer.measure(HEIGHT_PROBE, laneStyle))
    val lane: Dp = label + Dimens.space4 + Dimens.space12 + Dimens.space8

    fun height(hours: RecordHours): Dp =
        when {
            hours.form != Form.BLOCKS -> PLOT.dp
            hours.lanes.isEmpty() -> Dimens.minTouchTarget
            else -> maxOf(lane * hours.lanes.size, Dimens.minTouchTarget)
        }

    fun clock(minute: Int): TextLayoutResult = measurer.measure(StoryClock(minute % DAY).format(), metaStyle)

    fun name(
        text: String,
        width: Float,
    ): TextLayoutResult =
        measurer.measure(
            text,
            laneStyle,
            TextOverflow.Ellipsis,
            maxLines = SINGLE,
            constraints = Constraints(maxWidth = width.toInt()),
        )
}

@Composable
private fun rememberPen(): Pen {
    val measurer = rememberTextMeasurer(TEXTS)
    val colors = Studio.colors
    val meta = Studio.type.meta.copy(color = colors.onSurfaceMedium)
    val lane = Studio.type.label.copy(color = colors.onSurfaceHigh)
    val density = LocalDensity.current
    return remember(measurer, colors, meta, lane, density) {
        Pen(measurer, colors, meta, lane) { with(density) { it.size.height.toDp() } }
    }
}

/** The chosen row, or the silence between two of them. */
private fun DrawScope.choice(
    hours: RecordHours,
    chosen: List<Int>,
    colors: ColorTokens,
) {
    val places =
        hours.line.points
            .filter { it.row in chosen }
            .map { hours.place(it.minute) * size.width }
    if (places.isEmpty()) return
    val width = Size(places.max() - places.min(), size.height)
    drawRect(colors.surface3, Offset(places.min(), NOTHING), width)
    for (x in places) drawLine(colors.onSurfaceHigh, Offset(x, NOTHING), Offset(x, size.height), Dimens.space2.toPx())
}

/** Straight from one row to the next. Where the rows are silent there is no line. */
private fun DrawScope.level(
    hours: RecordHours,
    colors: ColorTokens,
) {
    drawLine(colors.outline, Offset.Zero, Offset(size.width, NOTHING), Dimens.outline.toPx())
    for (leg in hours.line.legs) {
        val ink = if (leg.charging) colors.accent else colors.onSurfaceMedium
        drawLine(ink, top(hours, leg.from), top(hours, leg.to), Dimens.space2.toPx(), StrokeCap.Round)
    }
    for (point in hours.line.points) {
        val at = top(hours, point)
        if (point.value == null) mute(at.x, colors) else drawCircle(colors.onSurfaceMedium, Dimens.space2.toPx(), at)
    }
}

/** Where a row stands. Without a number it stands on the ground. */
private fun DrawScope.top(
    hours: RecordHours,
    point: RecordLine.Point,
): Offset = Offset(hours.place(point.minute) * size.width, size.height * (GROUND - (hours.height(point) ?: NOTHING)))

/** A row without a number is still a row. It is marked on the ground line and claims no height. */
private fun DrawScope.mute(
    x: Float,
    colors: ColorTokens,
) {
    val from = Offset(x, size.height - Dimens.space8.toPx())
    drawLine(colors.onSurfaceMedium, from, Offset(x, size.height), Dimens.space2.toPx())
}

/** A bar stands on its minute, because no row says whether it counts the time before or after. */
private fun DrawScope.bars(
    hours: RecordHours,
    colors: ColorTokens,
) {
    val width = maxOf(hours.bar * size.width - Dimens.space2.toPx(), Dimens.space2.toPx())
    for (point in hours.line.points) {
        val at = top(hours, point)
        if (point.value == null) {
            mute(at.x, colors)
        } else {
            val height = maxOf(size.height - at.y, Dimens.outline.toPx())
            drawRect(colors.accent, Offset(at.x - width / HALF, size.height - height), Size(width, height))
        }
    }
}

private fun DrawScope.blocks(
    hours: RecordHours,
    pen: Pen,
) {
    val lane = size.height / maxOf(hours.lanes.size, SINGLE)
    val thick = if (hours.lanes.isEmpty()) Dimens.space24.toPx() else Dimens.space12.toPx()
    val below = if (hours.lanes.isEmpty()) (lane - thick) / HALF else (pen.label + Dimens.space4).toPx()
    hours.lanes.forEachIndexed { index, name ->
        drawText(
            pen.name(name, size.width),
            topLeft =
                Offset(
                    NOTHING,
                    lane * index,
                ),
        )
    }
    for (block in hours.line.blocks) {
        val top = lane * maxOf(hours.lanes.indexOf(block.name), FIRST) + below
        block(hours, block, Offset(NOTHING, top), thick, pen.colors.accent)
    }
}

/** A single row without an end is a mark of one width, whatever comes after it. */
private fun DrawScope.block(
    hours: RecordHours,
    block: RecordLine.Block,
    at: Offset,
    thick: Float,
    ink: Color,
) {
    val from = hours.place(block.from) * size.width
    val width = maxOf(hours.place(block.to) * size.width - from, Dimens.space2.toPx())
    drawRect(ink, Offset(from, at.y), Size(width, thick))
}

/** The clock under the drawing. The first and the last hour stay inside the edges. */
private fun DrawScope.clock(
    hours: RecordHours,
    pen: Pen,
) {
    drawLine(pen.colors.outline, Offset.Zero, Offset(size.width, NOTHING), Dimens.outline.toPx())
    for (minute in hours.marks) {
        val x = hours.place(minute) * size.width
        val text = pen.clock(minute)
        drawLine(pen.colors.outline, Offset(x, NOTHING), Offset(x, Dimens.space4.toPx()), Dimens.outline.toPx())
        val left = (x - text.size.width / HALF).coerceIn(NOTHING, maxOf(size.width - text.size.width, NOTHING))
        drawText(text, topLeft = Offset(left, Dimens.space4.toPx()))
    }
}
