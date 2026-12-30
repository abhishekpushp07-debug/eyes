package studio.ui.phone.plan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.MarkKind
import studio.script.model.scene.PlanMark
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.Dimens
import kotlin.math.ceil

private const val METRE = 100
private const val FAINT = 0.16f
private const val LIGHT = 3f
private const val GLOW = 0.6f
private const val NORTH = "N"
private const val UPWARD = 0
private const val WALL = 3
private const val PANE = 1.5f
private const val ARM = 5
private const val DISC = 11
private const val NAME_WIDTH = 104

/** Colours, line widths and written names. One pen draws every plan of a screen. */
internal class PlanPen(
    density: Density,
    private val measurer: TextMeasurer,
    val colors: ColorTokens,
    val names: TextStyle,
) {
    val wall = with(density) { WALL.dp.toPx() }
    val fine = with(density) { Dimens.outline.toPx() }
    val pane = with(density) { PANE.dp.toPx() }
    val ring = with(density) { Dimens.space2.toPx() }
    val arm = with(density) { ARM.dp.toPx() }
    private val widest = with(density) { NAME_WIDTH.sp.toPx() }.toInt()
    private val bold = names.copy(fontWeight = FontWeight.SemiBold)
    val sizes =
        with(density) {
            val sign = written("8", bold).size.toSize()
            PlanSizes(
                disc = maxOf(DISC.dp.toPx(), Offset(sign.width, sign.height).getDistance() * HALF),
                gap = Dimens.space4.toPx(),
                band = sign.height + Dimens.space16.toPx(),
                reach = Dimens.space24.toPx(),
                measure = { written(it, names).size.toSize() },
            )
        }

    fun written(
        text: String,
        style: TextStyle = names,
    ): TextLayoutResult = measurer.measure(text, style, constraints = Constraints(maxWidth = widest))

    /** A letter or a number in the middle of its disc. */
    fun DrawScope.sign(
        text: String,
        centre: Offset,
        color: Color,
    ) {
        val word = written(text, bold)
        drawText(word, color, centre - Offset(word.size.width * HALF, word.size.height * HALF))
    }
}

/** Draw the whole plan on its floor. Everything it needs was built beforehand. */
internal fun DrawScope.plan(
    plan: FloorPlan,
    signs: PlanSigns,
    paths: PlanPaths,
    pen: PlanPen,
) {
    val colors = pen.colors
    drawPath(paths.sights, colors.link, alpha = FAINT)
    drawPath(paths.things, colors.surface3)
    drawPath(paths.things, colors.outline, style = Stroke(pen.fine))
    drawPath(paths.fine, colors.onSurfaceLow, style = Stroke(pen.fine))
    drawPath(paths.walls, colors.onSurfaceHigh, style = Stroke(pen.wall, cap = StrokeCap.Square))
    plan.marks.filter { it.outline.size == POINT }.forEach { point(it, signs.layout, pen) }
    signs.labels.forEach { drawText(pen.written(it.text), topLeft = it.box.topLeft) }
    signs.pins.forEach { pin(it, signs, pen) }
    north(plan.frame.north, signs, pen)
    ruler(signs, pen)
}

/** The floor around the stand he came from. A light has no edge, a ring has one: nobody takes this for his choice. */
internal fun DrawScope.light(
    from: PlacedPin,
    paths: PlanPaths,
    pen: PlanPen,
) {
    val reach = pen.sizes.disc * LIGHT
    val fading =
        Brush.radialGradient(
            listOf(pen.colors.accent.copy(alpha = GLOW), Color.Transparent),
            from.centre,
            reach,
        )
    clipPath(paths.floor) { drawCircle(fading, reach, from.centre) }
}

/** A thing without an outline. A camera is a beak, a lamp a crossed circle, a person a dot, all others a square. */
private fun DrawScope.point(
    mark: PlanMark,
    layout: PlanLayout,
    pen: PlanPen,
) {
    val centre = layout.toPicture(mark.at)
    val ink = pen.colors.onSurfaceMedium
    when (mark.kind) {
        MarkKind.CAMERA -> {
            beak(centre, mark.look?.facing ?: UPWARD, pen.arm * TWICE, ink)
        }

        MarkKind.LIGHT -> {
            drawCircle(ink, pen.arm, centre, style = Stroke(pen.fine))
            cross(centre, pen.arm * HALF, pen.fine, ink)
        }

        MarkKind.PERSON -> {
            drawCircle(ink, pen.arm, centre)
        }

        MarkKind.THING, MarkKind.SEAT -> {
            drawRect(ink, centre - Offset(pen.arm, pen.arm) * HALF, Size(pen.arm, pen.arm))
        }
    }
}

private fun DrawScope.pin(
    placed: PlacedPin,
    signs: PlanSigns,
    pen: PlanPen,
) {
    val radius = pen.sizes.disc
    val colors = pen.colors
    when (val sign = placed.pin.sign) {
        is PlanSign.Thing -> {
            // A number that had to move aside keeps a line to its thing.
            drawLine(colors.pin, placed.centre, signs.layout.toPicture(placed.pin.at), pen.fine)
            drawCircle(colors.pin, radius, placed.centre)
            with(pen) { sign("${sign.number}", placed.centre, colors.surface0) }
        }

        is PlanSign.Stand -> {
            beak(placed.centre, sign.facing, radius + pen.arm, colors.accent)
            drawCircle(colors.accent, radius, placed.centre)
            with(pen) { sign(sign.letter, placed.centre, colors.onAccent) }
        }

        PlanSign.Tape -> {
            cross(placed.centre, pen.arm, pen.ring, colors.link)
        }
    }
}

/** A tip at [length] from the centre, looking [facing] degrees clockwise from the top. */
private fun DrawScope.beak(
    centre: Offset,
    facing: Int,
    length: Float,
    color: Color,
) = rotate(facing.toFloat(), centre) {
    val tip = Path()
    tip.outline(
        listOf(
            centre - Offset(NONE, length),
            centre + Offset(length * HALF, NONE),
            centre - Offset(length * HALF, NONE),
        ),
    )
    drawPath(tip, color)
}

private fun DrawScope.cross(
    centre: Offset,
    arm: Float,
    width: Float,
    color: Color,
) {
    drawLine(color, centre - Offset(arm, arm), centre + Offset(arm, arm), width)
    drawLine(color, centre - Offset(arm, -arm), centre + Offset(arm, -arm), width)
}

private fun DrawScope.north(
    facing: Int,
    signs: PlanSigns,
    pen: PlanPen,
) {
    val ink = pen.colors.onSurfaceMedium
    val letter = pen.written(NORTH)
    val foot = Offset(signs.north.right - pen.arm * TWICE, signs.north.center.y)
    beak(foot, facing, pen.arm * TWICE, ink)
    drawText(letter, topLeft = foot - Offset(letter.size.width + pen.arm * TWICE, letter.size.height * HALF))
}

private fun DrawScope.ruler(
    signs: PlanSigns,
    pen: PlanPen,
) {
    val ink = pen.colors.onSurfaceMedium
    val length = signs.layout.ruler
    val start = Offset(signs.ruler.left, signs.ruler.top + pen.arm * TWICE)
    val end = start + Offset(length * signs.layout.scale, NONE)
    val tick = Offset(NONE, pen.arm * HALF)
    drawLine(ink, start, end, pen.fine)
    drawLine(ink, start - tick, start + tick, pen.fine)
    drawLine(ink, end - tick, end + tick, pen.fine)
    val word = pen.written(if (length % METRE == UPWARD) "${length / METRE} m" else "$length cm")
    drawText(word, topLeft = start + Offset(NONE, ceil(tick.y)))
}

/** What was chosen gets a ring in the colour of an action. */
internal fun DrawScope.ring(
    id: String,
    signs: PlanSigns,
    pen: PlanPen,
) {
    val stroke = Stroke(pen.ring)
    val outline = signs.outline(id)
    if (outline != null) return drawPath(Path().apply { outline(outline) }, pen.colors.accent, style = stroke)
    val pin = signs.pins.find { it.pin.id == id } ?: return
    drawCircle(pen.colors.accent, pen.sizes.disc + pen.arm + pen.ring, pin.centre, style = stroke)
}
