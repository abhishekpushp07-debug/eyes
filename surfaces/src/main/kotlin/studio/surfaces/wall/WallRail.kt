package studio.surfaces.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import studio.script.model.words.P54Words
import studio.surfaces.film.AsList
import studio.surfaces.film.ListButton
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.ColorTokens

/**
 * The seconds around the line, as the camera in front saw them. The strip moves and the line stands still, so a thumb
 * never covers what it looks for. Seconds in which nothing moves are pale.
 */
@Composable
internal fun CameraStrip(
    state: WallState,
    look: WallLook,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(STRIP.dp)
            .background(Studio.colors.surface1)
            .pointerInput(state) {
                detectHorizontalDragGestures { change, moved ->
                    change.consume()
                    state.drag(-moved * CELL_MS / CELL.dp.toPx().toDouble(), reach = NO_CATCH)
                }
            }.clipToBounds()
            .graphicsLayer()
            .drawBehind {
                cells(state, look)
                if (state.untold) drawRect(Color.Black, Offset(center.x, EMPTY))
                drawLine(
                    ColorTokens.Dark.accent,
                    Offset(center.x, EMPTY),
                    Offset(center.x, size.height),
                    LINE.dp.toPx(),
                )
            },
    )
}

private fun DrawScope.cells(
    state: WallState,
    look: WallLook,
) {
    val wide = CELL.dp.toPx()
    val high = size.height - INSET.dp.toPx() * HALF
    val place = state.place
    val aside = (center.x / wide * CELL_MS).toLong()
    val last = (place + aside).coerceAtMost(state.clock.places.last) / CELL_MS
    for (cell in (place - aside).coerceAtLeast(state.clock.places.first) / CELL_MS..last) {
        val at = cell * CELL_MS
        val left = center.x + (at - place) * wide / CELL_MS
        val box = Rect(Offset(left, INSET.dp.toPx()), Size(wide, high))
        camera(look, state.clock, state.front, at, box)
        if (!state.moves(at)) drawRect(Color.Black, box.topLeft, box.size, alpha = PALE)
    }
}

private fun WallState.moves(from: Long): Boolean =
    lanes[front].any { it.film != null && it.from < from + CELL_MS && it.until > from }

/** The movement before, one frame back, play or pause, one frame on, the next movement, and all of them as a list. */
@Composable
internal fun WallControls(
    state: WallState,
    list: AsList,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        Control(P54Words.EVENT_BEFORE, Before, state::before)
        Control(P54Words.STEP_BACK, Back) { state.step(-ONE_FRAME) }
        Pressable(
            onClick = state::toggle,
            modifier = Modifier.size(PLAY.dp).background(Studio.colors.surface2, Studio.shapes.pill),
            description = Studio.lexicon.text(if (state.playing) P54Words.PAUSE else P54Words.PLAY),
        ) {
            Icon(if (state.playing) Icons.Pause else Icons.Play, null, Modifier.size(ICON.dp))
        }
        Control(P54Words.STEP_ON, On) { state.step(ONE_FRAME) }
        Control(P54Words.EVENT_NEXT, Next, state::next)
        ListButton(list)
    }
}

@Composable
private fun Control(
    word: String,
    icon: ImageVector,
    press: () -> Unit,
) {
    Pressable(press, description = Studio.lexicon.text(word)) { Icon(icon, null, Modifier.size(ICON.dp)) }
}

/** Filled marks jump from movement to movement, thin ones move by a single frame. */
private val Before by lazy { mark("M18 5V19L8 12ZM5 5V19", filled = true) }
private val Next by lazy { mark("M6 5V19L16 12ZM19 5V19", filled = true) }
private val Back by lazy { mark("M14 6L8 12L14 18", filled = false) }
private val On by lazy { mark("M10 6L16 12L10 18", filled = false) }

private fun mark(
    path: String,
    filled: Boolean,
): ImageVector {
    val ink = SolidColor(Color.Black)
    return ImageVector
        .Builder(defaultWidth = ICON.dp, defaultHeight = ICON.dp, viewportWidth = GRID, viewportHeight = GRID)
        .addPath(
            addPathNodes(path),
            fill = ink.takeIf { filled },
            stroke = ink,
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}

/** One second is as wide as one picture. */
private const val CELL_MS = 1_000L
private const val CELL = 72
private const val STRIP = 48
private const val INSET = 4
private const val LINE = 2
private const val PALE = 0.55f
private const val PLAY = 48
private const val ICON = 24
private const val GRID = 24f
private const val STROKE = 1.8f
private const val HALF = 2
private const val NO_CATCH = 0.0
private const val EMPTY = 0f
private const val ONE_FRAME = 1
