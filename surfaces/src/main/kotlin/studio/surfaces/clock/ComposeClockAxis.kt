package studio.surfaces.clock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.kernel.StoryInstant
import kotlin.math.abs
import kotlin.math.ceil

/** The list also exposes each endpoint as a labelled button, including coincident times. */
@Composable
internal fun clockAxis(
    points: ImmutableList<ClockDot>,
    action: ClockAction,
    style: ClockStyle,
) {
    val scope = rememberCoroutineScope()
    val viewport = remember(action, points) { AxisViewport(points) }
    val text = rememberTextMeasurer()
    val modifier =
        Modifier
            .fillMaxWidth()
            .height(HEIGHT.dp)
            .padding(horizontal = SIDE.dp)
            .clockGestures(viewport, action, scope)
    Canvas(modifier) {
        val axis = viewport.at(size.width / density) ?: return@Canvas
        val ink = style.body.color.takeOrElse { Color.Black }
        val accent = style.action.color.takeOrElse { ink }
        val y = BASELINE.dp.toPx()
        drawLine(ink, Offset(ZERO, y), Offset(size.width, y), density)
        labels(axis, style, text)
        val start = viewport.origin ?: action.first
        val end = if (viewport.origin == null) action.last else viewport.end
        if (start != null) band(axis, start, end, accent, text to style)
        for (cluster in axis.clusters(viewport.events)) {
            val center = Offset(cluster.x.toFloat() * density, y)
            val color = if (start in cluster.rows || end in cluster.rows) accent else ink
            drawCircle(color, RADIUS.dp.toPx(), center)
            if (cluster.rows.size > SINGLE) {
                val number = text.measure(cluster.rows.size.toString(), style.body)
                drawText(number, topLeft = Offset(center.x - number.size.width / HALF, ZERO))
            }
        }
    }
}

internal fun Modifier.clockGestures(
    viewport: AxisViewport,
    action: ClockAction,
    scope: CoroutineScope,
): Modifier = pointerInput(viewport) { gestures(viewport, action, scope) }

internal class AxisViewport(
    points: List<ClockDot>,
) {
    val events = AxisEvents(points) { it.at.epochMinute }
    private val from = events.first.toDouble() - BORDER
    private val to = events.last.toDouble() + BORDER
    private var window by mutableStateOf<TimeAxis?>(null)
    var origin by mutableStateOf<ClockDot?>(null)
    var end by mutableStateOf<ClockDot?>(null)
    var settling: Job? = null

    fun at(width: Float): TimeAxis? {
        if (width <= ZERO) return null
        return window?.copy(widthDp = width.toDouble()) ?: TimeAxis(from, to - from, width.toDouble())
    }

    fun transform(
        axis: TimeAxis,
        x: Double,
        scale: Float,
        shift: Float,
    ) {
        val factor = scale.toDouble().coerceAtLeast(axis.span / (to - from))
        val next = axis.zoom(x, factor).pan(shift.toDouble())
        val left = next.firstMinute.coerceIn(from, maxOf(from, to - next.span))
        window = next.copy(firstMinute = left)
    }

    fun settle(
        scope: CoroutineScope,
        axis: TimeAxis,
        velocity: Float,
    ) {
        settling =
            scope.launch {
                Animatable(ZERO).animateDecay(velocity, exponentialDecay()) {
                    transform(axis, ORIGIN, UNCHANGED, value)
                }
            }
    }
}

private fun TimeAxis.near(
    x: Float,
    view: AxisViewport,
): ClockDot? {
    val cluster = hit(x.toDouble(), clusters(view.events)) ?: return null
    if (cluster.rows.any { it.at != cluster.rows.first().at }) return null
    return cluster.rows.first()
}

private suspend fun PointerInputScope.gestures(
    viewport: AxisViewport,
    action: ClockAction,
    scope: CoroutineScope,
) {
    awaitEachGesture {
        // A running fling owns the viewport until another finger actually touches the axis.
        val down = awaitFirstDown()
        viewport.settling?.cancel()
        val width = size.width / density
        val axis = viewport.at(width) ?: return@awaitEachGesture
        val touch = AxisTouch(viewport, axis, density, down.position)
        touch.tracker.addPosition(down.uptimeMillis, down.position)
        if (action.intervals) touch.start()
        try {
            do {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) return@awaitEachGesture
                touch.move(event, viewConfiguration.touchSlop)
            } while (event.changes.any { it.pressed })
            touch.finish(action, scope)
        } finally {
            viewport.origin = null
            viewport.end = null
        }
    }
}

private class AxisTouch(
    private val viewport: AxisViewport,
    private val axis: TimeAxis,
    private val density: Float,
    private val down: Offset,
) {
    val tracker = VelocityTracker()
    private val width = axis.widthDp.toFloat()
    private var pinch = false
    private var moved = false

    fun start() {
        viewport.origin = pressedDot()
    }

    private fun pressedDot(): ClockDot? =
        if (abs(down.y / density - BASELINE) <= SIDE) axis.near(down.x / density, viewport) else null

    fun move(
        event: PointerEvent,
        slop: Float,
    ) {
        val point = event.changes.first()
        tracker.addPosition(point.uptimeMillis, point.position)
        if (event.changes.size > SINGLE) {
            pinch = true
            viewport.origin = null
            viewport.end = null
        }
        if ((point.position - down).getDistance() > slop) moved = true
        if (!moved && !pinch) return
        event.changes.forEach { it.consume() }
        val current = viewport.at(width) ?: return
        if (viewport.origin == null) {
            val center = event.changes.map { it.previousPosition.x }.average() / density
            viewport.transform(current, center, event.calculateZoom(), event.calculatePan().x / density)
        } else {
            viewport.end = axis.near(point.position.x / density, viewport)
        }
    }

    fun finish(
        action: ClockAction,
        scope: CoroutineScope,
    ) {
        if (pinch) return
        val start = viewport.origin
        val end = viewport.end
        when {
            !moved && start != null -> {
                action.tap(start)
            }

            !moved -> {
                pressedDot()?.let(action::previewStatement)
            }

            start != null && end != null -> {
                action.drag(start, end)
            }

            moved && start == null -> {
                viewport.settle(
                    scope,
                    viewport.at(width) ?: axis,
                    tracker.calculateVelocity().x / density,
                )
            }
        }
    }
}

private fun DrawScope.labels(
    axis: TimeAxis,
    style: ClockStyle,
    text: TextMeasurer,
) {
    val step = axis.tickMinutes
    var tick = ceil(axis.firstMinute / step).toLong() * step
    var right = ZERO
    while (tick <= axis.firstMinute + axis.span) {
        val x = axis.position(tick).toFloat() * density
        val at = StoryInstant(tick)
        val label = if (step >= DAY) at.date.format() else at.clock.format()
        val measured = text.measure(label, style.body)
        val left = (x - measured.size.width / HALF).coerceAtLeast(ZERO)
        if (left >= right && left + measured.size.width <= size.width) {
            drawText(measured, topLeft = Offset(left, LABEL.dp.toPx()))
            right = left + measured.size.width + GAP.dp.toPx()
        }
        tick += step
    }
}

private fun DrawScope.band(
    axis: TimeAxis,
    first: ClockDot,
    last: ClockDot?,
    color: Color,
    label: Pair<TextMeasurer, ClockStyle>,
) {
    val a = axis.position(first.at.epochMinute).toFloat() * density
    val y = BASELINE.dp.toPx()
    drawCircle(color, MARKER.dp.toPx(), Offset(a, y))
    if (last == null) return
    val b = axis.position(last.at.epochMinute).toFloat() * density
    drawCircle(color, MARKER.dp.toPx(), Offset(b, y))
    val height = MARKER.dp.toPx() * HALF
    drawRect(color.copy(alpha = TINT), Offset(minOf(a, b), y - height / HALF), Size(abs(b - a), height))
    val duration = axis.duration(first.at.epochMinute, last.at.epochMinute, label.second.minutes)
    val measured = label.first.measure(duration, label.second.title)
    drawText(measured, topLeft = Offset((size.width - measured.size.width) / HALF, DURATION.dp.toPx()))
}

private const val ZERO = 0f
private const val ORIGIN = 0.0
private const val UNCHANGED = 1f
private const val HEIGHT = 132
private const val BASELINE = 42
private const val LABEL = 58
private const val DURATION = 90
private const val SIDE = 24
private const val BORDER = 1.0
private const val MARKER = 10
private const val TINT = 0.25f
private const val RADIUS = 5
private const val SINGLE = 1
private const val HALF = 2f
private const val GAP = 8
private const val DAY = 1_440L
