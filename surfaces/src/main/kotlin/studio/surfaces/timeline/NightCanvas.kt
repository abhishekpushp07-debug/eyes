package studio.surfaces.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** What is laid out once for a width, a font and a look, and only drawn from then on. */
@Stable
internal class NightDesk(
    val style: NightStyle,
    val columns: NightColumns,
    val words: NightWords,
    density: Density,
) {
    /** A line of words over a line of time. */
    val room: WordRoom
    val line: Double
    val threads = ThreadPainter(style.inks)
    val writing = WordPainter(style, columns, words, columns.count == ALONE)

    init {
        with(density) {
            line = style.letters.time.lineHeight
                .toPx()
                .toDouble() / this.density
            val high =
                style.letters.words.lineHeight
                    .toPx()
                    .toDouble() / this.density
            room = WordRoom(high + line + BETWEEN, high)
        }
    }
}

/** [width] is the room for the rail and the threads in dp. */
@Composable
internal fun rememberDesk(
    night: Night,
    width: Double,
    style: NightStyle,
): NightDesk {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = NONE)
    return remember(night, width, style, density, measurer) {
        with(density) {
            val rail = night.days().maxOf { measurer.measure(it, style.letters.day).size.width } / this.density + BESIDE
            val letters =
                style.letters.time.lineHeight
                    .toPx() / this.density / TIME_LINE
            val columns = NightColumns.fitting(width, rail, night.lanes.size, letters)
            val room = columns.wordsWidth.dp.roundToPx()
            val words = NightWords(night, measurer, style.letters, room, columns.count == ALONE)
            NightDesk(style, columns, words, this)
        }
    }
}

/** One canvas. The view is read only while drawing, so that a pan or a pinch recomposes nothing. */
@Composable
internal fun nightCanvas(
    view: NightView,
    desk: NightDesk,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(desk) {
        while (desk.words.warm(FEW)) withFrameNanos {}
    }
    val density = LocalDensity.current.density
    Canvas(modifier.clipToBounds().onSizeChanged { view.resize(it.height.toDouble() / density) }) {
        night(view, desk)
    }
}

private fun DrawScope.night(
    view: NightView,
    desk: NightDesk,
) {
    val axis = view.axis ?: return
    val strands = view.strands(axis, desk.room)
    val shift = (axis.top - strands.plan.origin) * axis.scale
    with(desk.writing) { rail(axis, desk.line) }
    view.shown(desk.columns.count).forEachIndexed { column, lane ->
        val strand = view.moving(strands.lanes.first { it.lane.lane.id == lane }, shift)
        val spot =
            ThreadSpot(
                desk.columns
                    .thread(column)
                    .dp
                    .toPx(),
                shift,
                SOLID,
            )
        with(desk.threads) { thread(strand, spot) }
        with(desk.writing) { captions(strand, column, spot) }
    }
}

private const val NONE = 0
private const val ALONE = 1
private const val FEW = 6
private const val BETWEEN = 4.0
private const val SOLID = 1f

/** The margin at the edge of the screen and the one before the threads. */
private const val BESIDE = 18.0
private const val TIME_LINE = 16.0
