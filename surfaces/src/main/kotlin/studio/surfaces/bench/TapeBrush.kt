package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.ui.kit.Studio
import kotlin.math.ceil
import kotlin.math.floor

/** What strip and map are drawn from. */
@Immutable
internal class StripScene(
    val bench: SoundBench,
    val inks: List<LayerInk>,
    val ground: Color,
    val tick: Color,
) {
    val lengthMs: Long = bench.lengthMs
    val slices: List<Slice> = bench.slices()
}

/** Voice, room and what lies behind each have their own light, in the picture and on the fader. */
@Composable
@ReadOnlyComposable
internal fun layerLight(kind: LayerKind): Color =
    when (kind) {
        LayerKind.VOICE -> Studio.colors.onSurfaceHigh
        LayerKind.ROOM -> Studio.colors.link
        LayerKind.BEHIND -> Studio.colors.pin
    }

/** Every number and brush is ready before the first frame. Drawing reads them and allocates nothing. */
internal class TapeBrush(
    private val scene: StripScene,
    private val tape: Tape,
    private val density: Float,
    private val top: Float,
    private val bottom: Float = ORIGIN,
) {
    private val map = bottom > ORIGIN
    private val end = tape.px(scene.lengthMs)
    private val soft = tape.px(FREE_MS)
    private val clear = scene.ground.copy(alpha = ORIGIN)
    private val rising = Brush.horizontalGradient(listOf(clear, scene.ground), ORIGIN, soft)
    private val falling = Brush.horizontalGradient(listOf(scene.ground, clear), ORIGIN, soft)

    fun DrawScope.tape(
        shift: Float,
        hands: Hands,
    ) {
        translate(shift, top) {
            drawRect(scene.ground, Offset.Zero, Size(end, size.height - top - bottom))
            val front = hands.front()
            val under = if (front == LayerKind.ROOM) LayerKind.BEHIND else LayerKind.ROOM
            layer(shift, under, hands)
            fog(shift) { hands.fogBeyond(under, front, it) }
            layer(shift, front, hands)
            fog(shift) { hands.fog(front, it) }
            layer(shift, LayerKind.VOICE, hands)
            ticks(shift)
        }
    }

    private fun DrawScope.layer(
        shift: Float,
        kind: LayerKind,
        hands: Hands,
    ) {
        for (index in scene.inks.indices) {
            val ink = scene.inks[index]
            if (ink.kind != kind) continue
            if (hands.turn == FIRST) return picture(-shift, size.width - shift, ink, hands.ink(kind))
            seen(shift) { slice, from, to ->
                clipRect(from, ORIGIN, to, size.height) { picture(from, to, ink, hands.ink(kind, slice)) }
            }
        }
    }

    /** The slices in sight, each between two whole pixels, so that neighbours meet without a seam. */
    private inline fun DrawScope.seen(
        shift: Float,
        draw: (Slice, Float, Float) -> Unit,
    ) {
        for (index in scene.slices.indices) {
            val slice = scene.slices[index]
            val from = floor(tape.px(slice.fromMs))
            val to = if (index == scene.slices.lastIndex) end else floor(tape.px(slice.toMs))
            if (to > from && to + soft >= -shift && from - soft <= size.width - shift) draw(slice, from, to)
        }
    }

    private fun DrawScope.picture(
        from: Float,
        to: Float,
        ink: LayerInk,
        light: Float,
    ) {
        if (light <= ORIGIN) return
        for (row in tape.rowAt(from)..tape.rowAt(to)) {
            val sharp = if (map) null else ink.sharp(row)
            piece(sharp ?: ink.whole ?: return, sharp == null, row, ink.tint, light)
        }
    }

    /** One row of the recording. It is all of [picture], or its place in the [folded] whole. */
    private fun DrawScope.piece(
        picture: ImageBitmap,
        folded: Boolean,
        row: Int,
        tint: ColorFilter,
        light: Float,
    ) {
        val high = if (folded) picture.height / (tape.lastRow + NEXT) else picture.height
        if (high == FIRST) return
        val columns = picture.width * Tape.ROW_HIGH / high
        drawImage(
            picture,
            srcOffset = IntOffset(FIRST, if (folded) row * high else FIRST),
            srcSize = IntSize(picture.width, high),
            dstOffset = IntOffset(tape.left(row), FIRST),
            dstSize = IntSize(tape.width(row) * columns / Tape.ROW_COLUMNS, (size.height - top - bottom).toInt()),
            alpha = light,
            colorFilter = tint,
        )
    }

    /** Where somebody speaks, the voice lies like fog over the rest. In a pause the view is free. */
    private inline fun DrawScope.fog(
        shift: Float,
        thick: (Slice) -> Float,
    ) {
        val high = size.height - top - bottom
        var before = ORIGIN
        var open = ORIGIN
        seen(shift) { slice, from, to ->
            val now = thick(slice)
            if (now > ORIGIN && before == ORIGIN) translate(from - soft, ORIGIN) { edge(rising, high, now) }
            if (now == ORIGIN && before > ORIGIN) translate(from, ORIGIN) { edge(falling, high, before) }
            if (now > ORIGIN) drawRect(scene.ground, Offset(from, ORIGIN), Size(to - from, high), now)
            before = now
            open = to
        }
        if (before > ORIGIN) translate(open, ORIGIN) { edge(falling, high, before) }
    }

    private fun DrawScope.edge(
        side: Brush,
        high: Float,
        thick: Float,
    ) = drawRect(side, Offset.Zero, Size(soft, high), thick)

    /** A mark for every second shows that the strip moves, also where nothing sounds. The map has no room for them. */
    private fun DrawScope.ticks(shift: Float) {
        if (map) return
        val low = size.height - top
        var second = ceil(tape.ms(-shift) / SECOND_MS.toFloat()).toInt()
        val last = (tape.ms(size.width - shift) / SECOND_MS).toInt()
        while (second <= last) {
            val high = density * if (second % LONG_EVERY == FIRST) LONG_TICK else TICK
            val x = tape.px(second * SECOND_MS)
            drawLine(scene.tick, Offset(x, low - high), Offset(x, low), density)
            second++
        }
    }

    /** The pin goes with the recording. Under the line it is the head of the line itself; hollow where it was wrong. */
    fun DrawScope.pin(
        shift: Float,
        mark: Mark,
        color: Color,
    ) {
        val x = shift + tape.px(mark.pinMs ?: return)
        val round = density * if (map) TICK else HEAD
        val foot = size.height - bottom
        drawLine(color, Offset(x, top + round), Offset(x, foot), density, alpha = if (map) WHOLE else FAINT)
        drawCircle(color, round, Offset(x, top + round))
        if (mark.hollow) drawCircle(scene.ground, round - density * LINE, Offset(x, top + round))
    }

    fun DrawScope.line(
        x: Float,
        color: Color,
    ) {
        drawLine(color, Offset(x, top), Offset(x, size.height), density * LINE)
    }

    /** On the map: what the strip shows now, and the line in it. */
    fun DrawScope.sight(
        x: Float,
        width: Float,
        color: Color,
    ) {
        val high = size.height - top - bottom
        val round = CornerRadius(density * TICK)
        drawRoundRect(color, Offset(x - width / HALF, top), Size(width, high), round, alpha = SIGHT)
        drawLine(color, Offset(x, top), Offset(x, top + high), density * LINE)
    }

    private companion object {
        const val LONG_EVERY = 10
        const val TICK = 4f
        const val LONG_TICK = 9f
        const val LINE = 2f
        const val HEAD = 7f
        const val FAINT = 0.7f
        const val SIGHT = 0.16f
    }
}

/** The digits are laid out once. The running time only places them. */
internal class Figures(
    private val measure: (String) -> TextLayoutResult,
) {
    private val digits = Array(BASE) { measure(it.toString()) }
    private val colon = measure(":")
    private val point = measure(".")
    private val wide = digits.maxOf { it.size.width }.toFloat()
    val height: Float = digits.maxOf { it.size.height }.toFloat()

    fun DrawScope.write(
        ms: Long,
        center: Float,
    ) {
        val tenths = (ms / TENTH_MS).toInt()
        val minutes = tenths / MINUTE
        var x = center - (wide * (if (minutes < BASE) FEW else FEW + NEXT) + colon.size.width + point.size.width) / HALF
        if (minutes >= BASE) x = digit(minutes / BASE, x)
        x = digit(minutes % BASE, x)
        drawText(colon, topLeft = Offset(x, ORIGIN))
        x = digit(tenths % MINUTE / (BASE * BASE), x + colon.size.width)
        x = digit(tenths / BASE % BASE, x)
        drawText(point, topLeft = Offset(x, ORIGIN))
        digit(tenths % BASE, x + point.size.width)
    }

    private fun DrawScope.digit(
        value: Int,
        x: Float,
    ): Float {
        val sign = digits[value]
        drawText(sign, topLeft = Offset(x + (wide - sign.size.width) / HALF, ORIGIN))
        return x + wide
    }

    private companion object {
        const val BASE = 10
        const val MINUTE = 600
        const val FEW = 4
    }
}

@Composable
internal fun rememberFigures(): Figures {
    val measurer = rememberTextMeasurer()
    val style: TextStyle = Studio.type.label.copy(color = Studio.colors.onSurfaceHigh)
    return remember(measurer, style) { Figures { measurer.measure(it, style) } }
}
