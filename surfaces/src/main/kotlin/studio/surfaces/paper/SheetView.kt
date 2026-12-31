package studio.surfaces.paper

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import studio.script.model.story.PaperBox
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.paper.pen
import kotlin.math.roundToInt

/**
 * A sheet under the fingers: they move it and make it larger, and one tap asks what is there. Where nothing is found a ring
 * shows for a moment that the tap was felt. The [holes] are what has been cut out.
 */
@Composable
internal fun PaperDesk.sheetView(
    paper: DrawnPaper,
    pose: SheetPose,
    holes: ImmutableList<PaperBox>,
    modifier: Modifier = Modifier,
    found: (Offset) -> Boolean,
) {
    val ratio = paper.ratio(image)
    val ask by rememberUpdatedState(found)
    val ring = remember { FadingRing() }
    val scope = rememberCoroutineScope()
    val pen = Studio.colors.pen
    val line = with(LocalDensity.current) { remember(this) { Stroke(RING_LINE.dp.toPx()) } }
    Box(
        modifier
            .clipToBounds()
            .background(Studio.colors.surface1)
            .onSizeChanged { pose.lie(it.toSize(), ratio) }
            .sheetHands(pose)
            .pointerInput(pose) { detectTapGestures { if (!ask(it)) scope.launch { ring.show(it) } } }
            .drawWithContent {
                drawContent()
                drawCircle(pen, FINGER.dp.toPx(), ring.at, ring.left.value, line)
            },
    ) {
        val table = Studio.colors.surface0
        val shade = Studio.colors.onPaper.copy(alpha = SHADE)
        paper.Face(
            image,
            Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .fillMaxWidth()
                .brought(pose)
                .drawWithContent {
                    drawContent()
                    holes.forEach { hole(it, table, shade) }
                }.aspectRatio(ratio),
        )
    }
}

/**
 * Two fingers make the sheet larger and one moves it. Its window may begin at a [corner] of the room that the hands have. A finger
 * may come down on something that can be touched: detectTransformGestures would let go of the sheet there.
 */
internal fun Modifier.sheetHands(
    pose: SheetPose,
    corner: () -> Offset = { Offset.Zero },
): Modifier =
    pointerInput(pose) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var way = Offset.Zero
            var held = false
            do {
                val event = awaitPointerEvent()
                val pan = event.calculatePan()
                way += pan
                held =
                    held || event.changes.count { it.pressed } > ONE || way.getDistance() > viewConfiguration.touchSlop
                val centre = event.calculateCentroid(useCurrent = false)
                if (held && centre.isSpecified) {
                    pose.move(centre - corner(), pan, event.calculateZoom())
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

/** Draws the sheet where the hands have brought it. */
internal fun Modifier.brought(pose: SheetPose): Modifier =
    graphicsLayer {
        transformOrigin = TransformOrigin(START, START)
        scaleX = pose.scale
        scaleY = pose.scale
        translationX = pose.at.x
        translationY = pose.at.y
    }

/** One character out of its page, as high as [modifier] makes it and as wide as it is. */
@Composable
internal fun PaperDesk.inkCut(
    paper: DrawnPaper,
    place: PaperBox,
    modifier: Modifier = Modifier,
) {
    val shape = (place.width / place.height).toFloat() * paper.ratio(image)
    Box(modifier.aspectRatio(shape, matchHeightConstraintsFirst = true).clipToBounds()) {
        paper.Face(
            image,
            Modifier.layout { face, cut ->
                val wide = cut.maxWidth / place.width
                val tall = cut.maxHeight / place.height
                val page = face.measure(Constraints.fixed(wide.roundToInt(), tall.roundToInt()))
                layout(cut.maxWidth, cut.maxHeight) {
                    page.place(-(place.x * wide).roundToInt(), -(place.y * tall).roundToInt())
                }
            },
        )
    }
}

/** Through the hole one sees the table in the shadow of the paper. */
private fun ContentDrawScope.hole(
    place: PaperBox,
    table: Color,
    shade: Color,
) {
    val corner = Offset((place.x * size.width).toFloat(), (place.y * size.height).toFloat())
    val cut = Size((place.width * size.width).toFloat(), (place.height * size.height).toFloat())
    val edge = EDGE.dp.toPx()
    drawRect(table, corner, cut)
    drawRect(shade, corner, cut)
    drawRect(shade, corner, cut.copy(height = edge))
    drawRect(shade, corner, cut.copy(width = edge))
}

private class FadingRing {
    var at = Offset.Zero
        private set
    val left = Animatable(START)

    suspend fun show(at: Offset) {
        this.at = at
        left.snapTo(SEEN)
        left.animateTo(START, MotionTokens.timed(FADE_MS))
    }
}

/** A finger covers this much on every side of the point it means. */
internal const val FINGER: Int = 24
private const val START = 0f
private const val ONE = 1
private const val SEEN = 0.8f
private const val FADE_MS = 700
private const val RING_LINE = 2
private const val EDGE = 1
private const val SHADE = 0.3f
