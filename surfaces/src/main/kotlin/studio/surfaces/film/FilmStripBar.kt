package studio.surfaces.film

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.ui.kit.Studio
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The stills of a film under a line that stands still, so the thumb never covers what it looks for. A drag moves the
 * strip from the first pixel on, a tap brings what was touched under the line. [frame] is read while drawing: give it
 * something a drawing can observe. [runs] tells that the film moves by itself, which ends a strip that still rolls.
 */
@Composable
internal fun FilmStripBar(
    film: FilmDef,
    frame: () -> Int,
    onFrame: (Int) -> Unit,
    modifier: Modifier = Modifier,
    runs: () -> Boolean = { false },
) {
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    val hand = remember(film, scope) { StripHand(film.size.frames, scope) }
    SideEffect { hand.holds(frame, onFrame, runs, still) }
    val pictures = LocalFilmPictures.current
    val text = rememberTextMeasurer()
    val colors = Studio.colors
    val style = Studio.type.mono.copy(color = colors.onSurfaceHigh)
    val face = remember(text, style) { CounterFace(text, style) }
    val high = CELL.dp + with(LocalDensity.current) { face.high.toDp() } + EDGE.dp * HALF
    Spacer(
        modifier
            .fillMaxWidth()
            .height(high)
            .semantics {
                setProgress { onFrame(it.roundToInt().coerceIn(START, film.size.frames.dec())).let { true } }
                if (runs()) return@semantics
                progressBarRangeInfo =
                    ProgressBarRangeInfo(
                        frame().toFloat(),
                        ORIGIN..film.size.frames
                            .dec()
                            .toFloat(),
                    )
                stateDescription = film.size.time(frame())
            }.pointerInput(hand) { hands(hand, perFrame(film)) }
            .clipToBounds()
            .graphicsLayer()
            .drawBehind {
                with(face) { print(film.size.time(frame())) }
                stills(film, hand.place(frame()), pictures.of(film.stills.strip.sheet), colors.surface2)
                line(face.high.toFloat(), LINE + HALO, colors.surface0)
                line(face.high.toFloat(), LINE, colors.accent)
            },
    )
}

/** Minutes, seconds and frames, as whoever watches a recording writes them down. */
internal fun FilmSize.time(frame: Int): String {
    val seconds = frame / fps
    return "${seconds / MINUTE}:${two(seconds % MINUTE)}.${two(frame % fps)}"
}

private fun two(number: Int) = number.toString().padStart(DIGITS, '0')

private fun FilmDef.cellWide(high: Float) = high * size.width / size.height

private fun Density.perFrame(film: FilmDef) = film.cellWide(CELL.dp.toPx()) * film.stills.strip.count / film.size.frames

private suspend fun PointerInputScope.hands(
    hand: StripHand,
    perFrame: Float,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val from = hand.grab()
    val speed = VelocityTracker().apply { addPointerInputChange(down) }
    var finger = down
    var moved = false
    while (finger.pressed) {
        val event = awaitPointerEvent().changes.firstOrNull { it.id == down.id && !it.isConsumed }
        finger = event ?: return@awaitEachGesture
        speed.addPointerInputChange(finger)
        val way = finger.position.x - down.position.x
        moved = moved || abs(way) > viewConfiguration.touchSlop
        if (finger.pressed) hand.take(from - way / perFrame)
        if (moved) finger.consume()
    }
    if (moved) {
        hand.roll(-speed.calculateVelocity().x / perFrame)
    } else {
        hand.glide(from + (down.position.x - size.width / HALF) / perFrame)
    }
}

private fun DrawScope.stills(
    film: FilmDef,
    place: Float,
    sheet: ImageBitmap?,
    empty: Color,
) {
    val strip = film.stills.strip
    val high = CELL.dp.toPx()
    val wide = film.cellWide(high)
    val top = size.height - high - EDGE.dp.toPx()
    val start = center.x - place * perFrame(film)
    val seen =
        (-start / wide).toInt().coerceAtLeast(
            START,
        )..((size.width - start) / wide).toInt().coerceAtMost(strip.count.dec())
    for (cell in seen) {
        val left = start + cell * wide
        val part = sheet?.let { strip.part(cell, it) }
        if (part == null) {
            drawRect(empty, Offset(left, top), Size(wide, high))
        } else {
            val whole = IntSize(ceil(wide).toInt(), ceil(high).toInt())
            drawImage(sheet, part.topLeft, part.size, IntOffset(left.roundToInt(), top.roundToInt()), whole)
        }
    }
}

private fun DrawScope.line(
    top: Float,
    wide: Int,
    color: Color,
) = drawLine(color, Offset(center.x, top), Offset(center.x, size.height), wide.dp.toPx())

/** Digits are measured once, so a running film measures and composes nothing. */
private class CounterFace(
    text: TextMeasurer,
    style: TextStyle,
) {
    private val signs = "0123456789:.".associateWith { text.measure(it.toString(), style) }
    private val wide = signs.values.maxOf { it.size.width }
    val high = signs.values.maxOf { it.size.height }

    fun DrawScope.print(time: String) {
        val left = center.x - time.length * wide / HALF
        time.forEachIndexed {
            at,
            sign,
            ->
            signs[sign]?.let { drawText(it, topLeft = Offset(left + at * wide, ORIGIN)) }
        }
    }
}

private const val CELL = 44
private const val EDGE = 4
private const val LINE = 2
private const val HALO = 2
private const val MINUTE = 60
private const val DIGITS = 2
private const val START = 0
private const val ORIGIN = 0f
private const val HALF = 2f
