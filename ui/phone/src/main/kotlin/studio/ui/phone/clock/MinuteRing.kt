package studio.ui.phone.clock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorState
import studio.engine.director.SpanState
import studio.engine.director.TimePolicy
import studio.engine.session.TitleSession
import studio.ui.kit.Studio

private const val PER_MINUTE = 240
private const val TENTHS = 10
private const val NO_TIME = 0L
private const val NONE = 0
private const val NOWHERE = 0f
private const val AROUND = 4
private const val ABOVE = 2
private const val LINE = 1.5f
private const val TOP = 270f
private const val BOTTOM = 90f
private const val HALF = 0.5f
private const val HALF_TURN = 180f

/** The stretch that keeps real time now. At the player's own pace no minute runs. */
internal val DirectorState.minutes: SpanState?
    get() = span?.takeIf { timePolicy != TimePolicy.Untimed && it.totalMs > NO_TIME && it.storyMinutes > NONE }

private val SpanState.storyMinutes: Int get() = startsAt?.let { (endsAt - it).toInt() } ?: NONE

internal val LocalStretch: ProvidableCompositionLocal<SpanState?> = compositionLocalOf { null }

@Composable
internal fun TitleSession.stretch(): State<SpanState?> {
    val updates = remember(this) { state.map { it.director.minutes }.distinctUntilChanged() }
    return updates.collectAsState(state.value.director.minutes)
}

/** While the phone keeps real time, a ring goes around its clock once in every story minute. */
@Composable
public fun MinuteRing(
    span: SpanState?,
    content: @Composable () -> Unit,
) {
    Box(if (span == null) Modifier else Modifier.padding(end = AROUND.dp).goesAround(span)) { content() }
}

@Composable
private fun Modifier.goesAround(span: SpanState): Modifier {
    val perMinute = if (Studio.reduceMotion) TENTHS else PER_MINUTE
    val steps = span.storyMinutes * perMinute
    val left = rememberStepsLeft(span.running, steps)
    val ink = Studio.colors.onSurfaceHigh
    val rest = Studio.colors.outline
    return drawWithCache {
        val ring = pill()
        val line = PathMeasure().apply { setPath(ring, false) }
        val gone = Path()
        val stroke = Stroke(LINE.dp.toPx(), cap = StrokeCap.Round)
        onDrawBehind {
            val turn = (steps - left.intValue) % perMinute / perMinute.toFloat()
            gone.reset()
            line.getSegment(NOWHERE, line.length * turn, gone)
            drawPath(ring, rest, style = stroke)
            drawPath(gone, ink, style = stroke)
        }
    }
}

/** Around the digits, from the top and with the hands of a clock. */
private fun CacheDrawScope.pill(): Path {
    val side = AROUND.dp.toPx()
    val edge = ABOVE.dp.toPx()
    val box = Rect(-side, -edge, size.width + side, size.height + edge)
    val round = box.height * HALF
    return Path().apply {
        moveTo(box.center.x, box.top)
        lineTo(box.right - round, box.top)
        arcTo(Rect(box.right - box.height, box.top, box.right, box.bottom), TOP, HALF_TURN, false)
        lineTo(box.left + round, box.bottom)
        arcTo(Rect(box.left, box.top, box.left + box.height, box.bottom), BOTTOM, HALF_TURN, false)
        close()
    }
}
