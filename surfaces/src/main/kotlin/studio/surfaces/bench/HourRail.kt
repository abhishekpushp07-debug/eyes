package studio.surfaces.bench

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.abs

/** One known hour lies on the recording at a time. The same slip again takes it back, another one takes its place. */
internal fun SoundClock?.pressed(
    hour: SoundHour,
    placeMs: Long,
): SoundClock? = if (this?.hour == hour) null else SoundClock(hour, placeMs)

/** How far the times have come from the laid slip at [from] to a place [to]: they run out from it to both ends. */
internal fun reached(
    wave: Float,
    from: Float,
    to: Float,
    width: Float,
    soft: Float,
): Float = ((wave * (width + soft) - abs(to - from)) / soft).coerceIn(ORIGIN, WHOLE)

/** The hours the player knows already, each a slip of paper. One press lays it on the sound under the line. */
@Composable
internal fun hourRail(
    hours: PersistentList<SoundHour>,
    clock: SoundClock?,
    press: (SoundHour) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hours.isEmpty()) return
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space16),
        Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        for (hour in hours) slip(hour, clock?.hour == hour) { press(hour) }
    }
}

/**
 * Hangs right below the map and is as wide, so a time stands where its moment is. Where an hour is [asked] for it says first what
 * a slip is for, and then what came of it: when the recording began and when it ended. It never says that a slip fits.
 */
@Composable
internal fun hourAxis(
    clock: SoundClock?,
    lengthMs: Long,
    modifier: Modifier = Modifier,
    asked: Boolean = true,
) {
    val line =
        with(LocalDensity.current) {
            Studio.type.label.lineHeight
                .toDp()
        }
    Box(modifier.fillMaxWidth().height(line + AXIS.dp + AXIS.dp), Alignment.Center) {
        if (asked && clock == null) slipsSay()
        times(clock, lengthMs)
    }
}

/** What a slip is for. */
@Composable
internal fun slipsSay(modifier: Modifier = Modifier) =
    Text(Studio.lexicon.text(P62Words.HOURS), modifier, Studio.type.label, Studio.colors.onSurfaceMedium, NEXT)

/** A slip that is laid leaves its empty place behind, so that it can be found and taken back. */
@Composable
private fun slip(
    hour: SoundHour,
    laid: Boolean,
    press: () -> Unit,
) {
    val colors = Studio.colors
    val time = hour.clock.format()
    val face = if (laid) Modifier else Modifier.background(colors.paper, Studio.shapes.card)
    Pressable(
        press,
        Modifier
            .semantics { selected = laid }
            .then(face)
            .border(Studio.dimens.outline, colors.outline, Studio.shapes.card),
        description = Studio.lexicon.text(P62Words.HOUR, "text" to hour.text, "time" to time),
    ) {
        val ink = if (laid) colors.onSurfaceMedium else colors.onPaper
        Row(
            Modifier.padding(Studio.dimens.space16, Studio.dimens.space8),
            Arrangement.spacedBy(Studio.dimens.space12),
            Alignment.CenterVertically,
        ) {
            Text(hour.text, Modifier.widthIn(max = WIDEST.dp), Studio.type.body, ink, TWO_LINES)
            Text(time, style = Studio.type.label, color = ink)
        }
    }
}

/** From the slip the times run out along the whole recording: that is what one known hour is good for. */
@Composable
private fun times(
    clock: SoundClock?,
    lengthMs: Long,
) {
    val wave = rememberArrival(clock, WAVE_MS)
    if (clock == null) return
    val words = Studio.lexicon
    val ended = clock.at(lengthMs).format()
    val began = words.text(P62Words.BEGAN, "time" to clock.begins.format())
    val span = words.text(P62Words.SPAN, "from" to clock.begins.format(), "to" to ended)
    val measurer = rememberTextMeasurer()
    val style = Studio.type.label.copy(color = Studio.colors.onSurfaceHigh)
    val light = Studio.colors.accent
    Spacer(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clearAndSetSemantics {
                contentDescription = span
                liveRegion = LiveRegionMode.Polite
            }.drawWithCache {
                val ends =
                    Ends(measurer.measure(began, style), measurer.measure(ended, style), size.width, SIDE.dp.toPx())
                val from = Tape.map(size.width, lengthMs).px(clock.laidAtMs)
                val soft = SOFT.dp.toPx()
                val high = AXIS.dp.toPx()
                onDrawBehind {
                    val way = wave.value * size.width
                    val right = Offset((from + way).coerceAtMost(size.width), high)
                    drawLine(light, Offset((from - way).coerceAtLeast(ORIGIN), high), right, density)
                    drawCircle(light, DOT.dp.toPx(), Offset(from, high))
                    val start = reached(wave.value, from, ORIGIN, size.width, soft)
                    val end = reached(wave.value, from, size.width, size.width, soft)
                    drawText(ends.first, topLeft = Offset(ends.margin, high + high), alpha = start)
                    ends.last?.let { drawText(it, topLeft = Offset(ends.lastPx, high + high), alpha = end) }
                }
            },
    )
}

/** The times at both ends of the recording. With large letters only the beginning has room, and that is what the player asks for. */
internal class Ends(
    val first: TextLayoutResult,
    last: TextLayoutResult,
    widthPx: Float,
    val margin: Float,
) {
    val lastPx: Float = widthPx - margin - last.size.width
    val last: TextLayoutResult? = last.takeIf { margin + first.size.width + margin <= lastPx }
}

/** The slip on the strip. It is pinned to the sound and not to the line: when the strip slides, it goes with its sound. */
@Composable
internal fun laidHour(
    clock: SoundClock?,
    reel: Reel,
    lengthMs: Long,
    modifier: Modifier = Modifier,
) {
    val drop = rememberArrival(clock, DROP_MS)
    if (clock == null) return
    val density = LocalDensity.current.density
    val tape = remember(density, lengthMs) { Tape.strip(density, lengthMs) }
    val measurer = rememberTextMeasurer()
    val style = Studio.type.label.copy(color = Studio.colors.onPaper)
    val paper = Studio.colors.paper
    val edge = Studio.colors.onSurfaceMedium
    Spacer(
        modifier.clipToBounds().drawWithCache {
            val time = measurer.measure(clock.hour.clock.format(), style)
            val margin = SIDE.dp.toPx()
            val flag = Size(time.size.width + margin + margin, time.size.height + margin)
            onDrawBehind {
                val x = size.width / HALF + tape.px(clock.laidAtMs) - tape.px(reel.placeMs)
                val y = size.height - flag.height * drop.value
                val round = CornerRadius(margin / HALF)
                drawLine(edge, Offset(x, size.height * (WHOLE - drop.value)), Offset(x, size.height), density)
                drawRoundRect(paper, Offset(x, y), flag, round)
                drawRoundRect(edge, Offset(x, y), flag, round, Stroke(density))
                drawText(time, topLeft = Offset(x + margin, y + margin / HALF))
            }
        },
    )
}

/** Comes in once for every new slip. A slip that lay there already as the bench opened just lies there. */
@Composable
private fun rememberArrival(
    clock: SoundClock?,
    ms: Int,
): Animatable<Float, *> {
    val opening = remember { Opening() }
    val still = Studio.reduceMotion || !opening.over
    val arrival = remember(clock) { Animatable(if (still) WHOLE else ORIGIN) }
    SideEffect { opening.over = true }
    LaunchedEffect(arrival) { arrival.animateTo(WHOLE, MotionTokens.timed(ms)) }
    return arrival
}

private const val WAVE_MS = 420
private const val DROP_MS = 180
private const val AXIS = 4
private const val DOT = 3
private const val SIDE = 8
private const val SOFT = 32
private const val WIDEST = 220
private const val TWO_LINES = 2
