package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.abs

private const val HALF = 0.5f
private const val NEAR = 0.05
private const val EDGE = 0f
private const val ENDS = 2
private const val LINE = 3
private const val HALO = 2
private const val BEAM = 10
private const val RING = 18
private const val DOT = 5
private const val DOT_WIDE = 1f

/** What the player did in a place: the thing he chose, and the tape from point to point with its reading. */
@Immutable
internal data class PlaceMarks(
    val chosen: ScenePoint? = null,
    val tape: List<ScenePoint> = emptyList(),
    val reading: String = "",
    /** An old length on the same two points. */
    val laid: Laid? = null,
)

/** Colours and widths of the marks. They are the same over the model, a round and a still. */
internal class MarkPen(
    density: Density,
    val measurer: TextMeasurer,
    val colors: ColorTokens,
    val text: TextStyle,
) {
    val line = with(density) { LINE.dp.toPx() }
    val halo = with(density) { HALO.dp.toPx() }
    val under = line + halo + halo
    val beam = with(density) { BEAM.dp.toPx() }
    val ring = with(density) { RING.dp.toPx() }
    val dot = with(density) { DOT.dp.toPx() }
}

@Composable
internal fun rememberMarkPen(): MarkPen {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val colors = Studio.colors
    val text = Studio.type.label
    return remember(density, measurer, colors, text) { MarkPen(density, measurer, colors, text) }
}

internal fun DrawScope.marks(
    marks: PlaceMarks,
    sight: PlaceSight,
    pen: MarkPen,
) {
    marks.chosen?.let(sight::project)?.let { ring(on(it), pen) }
    val ends = if (marks.tape.size == ENDS) sight.line(marks.tape.first(), marks.tape.last()) else null
    ends?.let { (from, to) -> line(on(from), on(to), pen) }
    marks.laid?.let { beam(it, marks.tape, sight, pen) }
    marks.tape.mapNotNull(sight::project).forEach { dot(on(it), pen) }
    ends?.let { (from, to) -> reading(marks.reading, on(from), on(to), pen) }
}

private fun DrawScope.on(point: PicturePoint) =
    Offset((point.x * size.width).toFloat(), (point.y * size.height).toFloat())

/** The part of a line that lies before the eye. */
internal fun PlaceSight.line(
    from: ScenePoint,
    to: ScenePoint,
): Pair<PicturePoint, PicturePoint>? {
    val near = (from - eye) dot look.ahead
    val far = (to - eye) dot look.ahead
    if (maxOf(near, far) <= NEAR) return null
    val cut = from + (to - from) * ((NEAR - near) / (far - near))
    val a = project(if (near < NEAR) cut else from) ?: return null
    val b = project(if (far < NEAR) cut else to) ?: return null
    return a to b
}

private fun DrawScope.ring(
    at: Offset,
    pen: MarkPen,
) {
    drawCircle(pen.colors.surface0, pen.ring, at, style = Stroke(pen.under))
    drawCircle(pen.colors.accent, pen.ring, at, style = Stroke(pen.line))
}

internal fun DrawScope.line(
    from: Offset,
    to: Offset,
    pen: MarkPen,
) {
    drawLine(pen.colors.surface0, from, to, pen.under, StrokeCap.Round)
    drawLine(pen.colors.link, from, to, pen.line, StrokeCap.Round)
}

internal fun DrawScope.dot(
    at: Offset,
    pen: MarkPen,
) {
    drawCircle(pen.colors.surface0, pen.dot + pen.halo, at)
    drawCircle(pen.colors.link, pen.dot, at)
}

/** The number stands beside the middle of the line, never on it, and never leaves the picture. */
internal fun DrawScope.reading(
    text: String,
    from: Offset,
    to: Offset,
    pen: MarkPen,
) {
    if (text.isEmpty()) return
    val word = pen.measurer.measure(text, pen.text)
    val inner = word.size.toSize()
    val box = Size(inner.width + pen.ring, inner.height + pen.dot)
    val way = to - from
    val across = Offset(way.y, -way.x) / maxOf(way.getDistance(), DOT_WIDE)
    val aside = if (across.y > EDGE) -across else across
    val far = (abs(aside.x) * box.width + abs(aside.y) * box.height) * HALF + pen.ring
    val middle = (from + to) * HALF + aside * far
    val corner =
        Offset(
            (middle.x - box.width * HALF).coerceIn(EDGE, maxOf(EDGE, size.width - box.width)),
            (middle.y - box.height * HALF).coerceIn(EDGE, maxOf(EDGE, size.height - box.height)),
        )
    drawRoundRect(pen.colors.surface0, corner, box, CornerRadius(box.height * HALF))
    drawText(word, pen.colors.onSurfaceHigh, corner + Offset(pen.ring, pen.dot) * HALF)
}
