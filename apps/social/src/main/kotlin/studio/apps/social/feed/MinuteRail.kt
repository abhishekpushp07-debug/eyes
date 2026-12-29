package studio.apps.social.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.Dimens

private const val WIDEST = "00:00"
private const val MARGIN_DP = 58
private const val SINGLE = 1
private const val TOP = 0f
private const val HALF = 2f

/** Every minute the app knows stands on this line, what people say stands beside it. */
@Immutable
internal data class Rail(
    val minute: Dp,
    val beside: Boolean,
) {
    val line: Dp get() = if (beside) Dimens.space16 + minute + Dimens.space8 else Dimens.space16

    /** Where the words begin, seen from the line. */
    val gap: Dp get() = if (beside) Dimens.space16 else Dimens.space12
}

/** Where a row meets the line: something begins there, something was changed there, or nothing. */
internal enum class Knot { BEGIN, CHANGE, NONE }

/** Measured once for the screen. Large type gives the margin back and puts the minute above the words. */
@Composable
internal fun rememberRail(): Rail {
    val measurer = rememberTextMeasurer(SINGLE)
    val style = Studio.type.mono
    val density = LocalDensity.current
    return remember(measurer, style, density) {
        val width =
            with(density) {
                measurer
                    .measure(WIDEST, style)
                    .size.width
                    .toDp()
            }
        Rail(width, beside = width <= MARGIN_DP.dp)
    }
}

/** It is [broken] where time passes and nothing is there. */
@Composable
internal fun Modifier.railLine(
    rail: Rail,
    broken: Boolean = false,
): Modifier {
    val ink = Studio.colors.outline
    return drawBehind {
        val x = rail.line.toPx()
        val dash = if (broken) Dimens.space4.toPx().let { PathEffect.dashPathEffect(floatArrayOf(it, it)) } else null
        drawLine(ink, Offset(x, TOP), Offset(x, size.height), Dimens.outline.toPx(), pathEffect = dash)
    }
}

/** The minute and the first line of the words share one baseline, whatever script the words are in, and are read out as one. */
@Composable
internal fun RailRow(
    rail: Rail,
    minute: String,
    knot: Knot,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val size = Studio.dimens
    Row(modifier.fillMaxWidth().padding(end = size.space16).semantics(mergeDescendants = true) {}) {
        if (rail.beside) {
            val stamp = Modifier.alignByBaseline().padding(start = size.space16).knot(knot, rail.minute + size.space8)
            Minute(minute, stamp.width(rail.minute))
            Box(Modifier.alignByBaseline().padding(start = size.space8 + rail.gap)) { content() }
        } else {
            Above(rail, minute, knot, content)
        }
    }
}

/** In large type a beginning has its minute above it, and a change stands in one line with its own. */
@Composable
private fun Above(
    rail: Rail,
    minute: String,
    knot: Knot,
    content: @Composable () -> Unit,
) {
    val stamp = Modifier.knot(knot, -rail.gap)
    val place = Modifier.padding(start = rail.line + rail.gap)
    if (minute.isEmpty()) {
        Box(place.then(stamp)) { content() }
    } else if (knot == Knot.CHANGE) {
        Row(place, Arrangement.spacedBy(Studio.dimens.space12)) {
            Minute(minute, Modifier.alignByBaseline().then(stamp))
            Box(Modifier.alignByBaseline()) { content() }
        }
    } else {
        Column(place) {
            Minute(minute, stamp)
            content()
        }
    }
}

@Composable
private fun Minute(
    minute: String,
    modifier: Modifier,
) {
    Text(minute, modifier, Studio.type.mono, Studio.colors.onSurfaceHigh, SINGLE)
}

/** A full knot for a beginning, a hollow one for every change. It hangs on the minute, [at] from its left edge. */
@Composable
private fun Modifier.knot(
    knot: Knot,
    at: Dp,
): Modifier {
    if (knot == Knot.NONE) return this
    val ink = Studio.colors.onSurfaceLow
    val ground = Studio.colors.surface0
    return drawBehind {
        val center = Offset(at.toPx(), size.height / HALF)
        val radius = Dimens.space4.toPx()
        if (knot == Knot.BEGIN) {
            drawCircle(ink, radius, center)
        } else {
            drawCircle(ground, radius, center)
            drawCircle(ink, radius, center, style = Stroke(Dimens.outline.toPx()))
        }
    }
}
