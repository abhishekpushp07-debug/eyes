package studio.surfaces.paper

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import studio.script.model.story.PaperPoint
import studio.script.model.story.PaperSize
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer

@Composable
internal fun foldTime(): Int = if (Studio.reduceMotion) NOW else FOLD_MS

/**
 * Alone the letter fills the table. With an envelope both share one scale, chosen for the largest envelope: nothing grows
 * when another one is laid down.
 */
@Composable
internal fun foldStage(
    table: FoldTable,
    letter: DrawnPaper,
    envelopes: ImmutableList<PaperSize>,
    image: @Composable (String) -> ImageBitmap?,
    modifier: Modifier,
) {
    val size = table.sheet.size
    BoxWithConstraints(modifier) {
        val alone = table.envelope == null
        val wide = maxOf(size.width, envelopes.maxOf { it.width })
        val tall = if (alone) size.height else size.height + FoldTable.AIR + envelopes.maxOf { it.height }
        val mm by animateDpAsState(minOf(maxWidth / wide, maxHeight / tall), tween(foldTime()), label = "scale")
        Box(Modifier.fillMaxSize().slides(table, mm)) {
            val below = Modifier.align(Alignment.TopCenter).offset(y = mm * (size.height + FoldTable.AIR))
            val paper = Studio.colors.paper
            val ink = Studio.colors.onPaper
            table.envelope?.let { Box(below.size(mm * it.width, mm * it.height).drawBehind { inside(paper, ink) }) }
            letter(table, letter, mm, image, Modifier.align(Alignment.TopCenter))
            // Whoever touches the envelope means the envelope. The letter lies around and under it, and would unfold.
            val own = below.pointerInput(Unit) { detectTapGestures { } }
            table.envelope?.let { Box(own.size(mm * it.width, mm * it.height).drawBehind { front(paper, ink) }) }
        }
    }
}

/** One finger pushes the packet down. It stops where the paper stops it. */
@Composable
private fun Modifier.slides(
    table: FoldTable,
    mm: Dp,
): Modifier {
    val hands = rememberCoroutineScope()
    val haptics = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val time = foldTime()
    val pixels = with(LocalDensity.current) { mm.toPx() }
    val drag =
        rememberDraggableState { way ->
            hands.launch {
                val moving = !table.stopped
                table.push(way / pixels)
                if (moving && table.stopped) haptics?.invoke(tick)
            }
        }
    return draggable(drag, Orientation.Vertical, table.envelope != null, onDragStopped = { table.release(time) })
}

@Composable
private fun letter(
    table: FoldTable,
    paper: DrawnPaper,
    mm: Dp,
    image: @Composable (String) -> ImageBitmap?,
    modifier: Modifier,
) {
    val lex = Studio.lexicon
    val hands = rememberCoroutineScope()
    val time = foldTime()
    val size = table.sheet.size
    val packet = table.sheet.packet(table.pose)
    val state = lex.text(P59Words.PACKET, "width" to "${packet.width}", "height" to "${packet.height}")
    val folds =
        table.sheet.creases.mapIndexed { index, crease ->
            val word = if (crease in table.pose.turned) P59Words.UNFOLD else P59Words.FOLD
            CustomAccessibilityAction(lex.text(word, "number" to "${index.inc()}")) {
                hands.launch { table.fold(crease, time) }
                true
            }
        }
    paper.Face(
        image,
        modifier
            .lies(table, mm, layFor(table, if (Studio.reduceMotion) snap() else tween(time)))
            .size(mm * size.width, mm * size.height)
            .semantics {
                contentDescription = paper.says
                stateDescription = state
                customActions = folds
            }.pointerInput(table) {
                detectTapGestures { touch ->
                    val at = PaperPoint((touch.x / this.size.width).toDouble(), (touch.y / this.size.height).toDouble())
                    hands.launch { table.fold(table.sheet.nearest(table.pose, at), time) }
                }
            }.foldedPaper(table, Studio.colors.paper, Studio.colors.onPaper),
    )
}

/** Where the packet's middle is on the sheet, how high it hangs, and whether it lies on its side. All in millimetres. */
@Immutable
private class Lay(
    val x: State<Float>,
    val y: State<Float>,
    val height: State<Float>,
    val angle: State<Float>,
)

@Composable
private fun layFor(
    table: FoldTable,
    spec: AnimationSpec<Float>,
): Lay {
    val size = table.sheet.size
    val place = table.sheet.place(table.pose)
    val x = animateFloatAsState(((place.x + place.width * MIDDLE) * size.width).toFloat(), spec, label = "x")
    val y = animateFloatAsState(((place.y + place.height * MIDDLE) * size.height).toFloat(), spec, label = "y")
    val rest = if (table.envelope == null) size.height * HALF else size.height - table.height() * HALF
    val height = animateFloatAsState(rest, spec, label = "height")
    val angle = animateFloatAsState(if (table.slot?.lying == true) QUARTER else NONE, spec, label = "angle")
    return Lay(x, y, height, angle)
}

private fun Modifier.lies(
    table: FoldTable,
    mm: Dp,
    lay: Lay,
): Modifier =
    graphicsLayer {
        val sheet = table.sheet.size
        translationX = (sheet.width * HALF - lay.x.value) * mm.toPx()
        translationY = (lay.height.value + table.pushed - lay.y.value) * mm.toPx()
        transformOrigin = TransformOrigin(lay.x.value / sheet.width, lay.y.value / sheet.height)
        rotationZ = lay.angle.value
    }

/** The open envelope from behind: its flap stands up and one looks into the dark. */
private fun DrawScope.inside(
    paper: Color,
    ink: Color,
) {
    val flap = Path()
    flap.moveTo(NONE, NONE)
    flap.lineTo(size.width * HALF, -size.height * FLAP)
    flap.lineTo(size.width, NONE)
    flap.close()
    drawPath(flap, paper)
    drawPath(flap, ink, alpha = INSIDE)
    drawRect(paper)
    drawRect(ink, alpha = INSIDE)
}

private fun DrawScope.front(
    paper: Color,
    ink: Color,
) {
    drawRect(paper)
    drawRect(ink, alpha = SHADE)
    val seams = Path()
    seams.moveTo(NONE, NONE)
    seams.lineTo(size.width * HALF, size.height * SEAM)
    seams.lineTo(size.width, NONE)
    seams.moveTo(NONE, size.height)
    seams.lineTo(size.width * HALF, size.height * SEAM)
    seams.lineTo(size.width, size.height)
    drawPath(seams, ink, alpha = INSIDE, style = Stroke(density))
    drawLine(ink, Offset.Zero, Offset(size.width, NONE), density, alpha = MOUTH)
}

private const val NOW = 0
private const val FOLD_MS = 220
private const val NONE = 0f
private const val HALF = 0.5f
private const val MIDDLE = 0.5
private const val QUARTER = 90f
private const val FLAP = 0.42f
private const val SEAM = 0.55f
private const val SHADE = 0.05f
private const val INSIDE = 0.22f
private const val MOUTH = 0.4f
