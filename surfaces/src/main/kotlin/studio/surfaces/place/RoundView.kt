package studio.surfaces.place

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlacePictures
import studio.render.scene3d.host.placeGestures
import studio.script.model.scene.StandPicture
import studio.ui.kit.Studio
import kotlin.math.roundToInt

private const val STILL_SHAPE = 0.75f
private const val WIDEST_SHAPE = 2f
private const val NONE = 0
private const val HALF = 2
private const val ONE = 1

/** So many columns of its neighbour a facet goes on with. On a small screen that is just more than a pixel. */
private const val SPARE = 4

/** One baked picture of a place on the screen. With a [round] it is the strip for the whole turn, without one a still. */
@Stable
internal class StandShot(
    val picture: StandPicture,
    val image: ImageBitmap,
    val round: RoundMath? = null,
)

/**
 * A stand in a picture. It takes the hand and gives the names that the model takes and gives, and [over] draws on it
 * with the projection of the model. Turning only draws: nothing is composed or measured again. What lies [near] is seen
 * from close by, until he does something else.
 */
@Composable
@Suppress("LongParameterList") // What he sees, what he does, and what he sees from close by.
internal fun RoundView(
    shot: StandShot,
    pictures: PlacePictures,
    onTouch: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    near: List<ScenePoint> = emptyList(),
    over: DrawScope.(PlaceSight) -> Unit = {},
) {
    val touched by rememberUpdatedState(onTouch)
    val sight = pictures.sight.collectAsState()
    val size = remember { mutableStateOf(IntSize.Zero) }
    val reach = with(LocalDensity.current) { Studio.dimens.space24.toPx() }
    val calm = Studio.reduceMotion
    LaunchedEffect(pictures) { pictures.play() }
    val closer = rememberCloser(near, pictures.sight, sight, shot)
    val hand =
        remember(shot, pictures, reach, calm, closer) {
            Modifier.placeGestures(pictures, calm) { x, y ->
                val (width, height) = size.value.toSize()
                val part = closer.part
                val finger = part.whole(PicturePoint(x.toDouble() / width, y.toDouble() / height))
                val names = shot.names(pictures.place, sight.value, finger, reach.toDouble() / height * part.share)
                // From close by most of the room is out of his reach. Then a finger on nothing is a step back.
                if (!closer.back() || names.isNotEmpty()) touched(names)
            }
        }
    Canvas(
        modifier
            .background(Studio.colors.surface0)
            .shape(if (shot.round == null) STILL_SHAPE..STILL_SHAPE else STILL_SHAPE..WIDEST_SHAPE)
            .clipToBounds()
            .onSizeChanged {
                size.value = it
                pictures.picture(it.width, it.height)
            }.then(hand),
    ) {
        // The state says when to draw again. After a change of size it comes a frame later than the camera itself.
        val seen = sight.value.let { pictures.sight.value }
        only(closer.part) { picture(shot, seen) }
        over(closer.part.of(seen))
    }
}

private fun DrawScope.picture(
    shot: StandShot,
    sight: PlaceSight,
) {
    val image = shot.image
    if (shot.round == null) {
        drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        return
    }
    shot.round.seen(sight, size) { columns, onto ->
        // The phone draws every edge soft, and without the spare columns the ground would shine through as a fine line.
        val part = IntSize(minOf(columns.count() + SPARE, image.width - columns.first), image.height)
        withTransform({ transform(onto) }) {
            // The last facet has nothing to go on with, so the first one begins earlier, under it.
            if (columns.first == NONE) {
                drawImage(
                    image,
                    srcSize = IntSize(ONE, image.height),
                    dstOffset = IntOffset(-SPARE, NONE),
                    dstSize = IntSize(SPARE + ONE, image.height),
                )
            }
            drawImage(image, srcOffset = IntOffset(columns.first, NONE), srcSize = part, dstSize = part)
        }
    }
}

/** As large as it can be in one of these shapes, width to height, and in the middle of what is left. */
private fun Modifier.shape(allowed: ClosedFloatingPointRange<Float>): Modifier =
    layout { measurable, room ->
        val shape = (room.maxWidth.toFloat() / room.maxHeight).coerceIn(allowed)
        val width = minOf(room.maxWidth, (room.maxHeight * shape).roundToInt())
        val height = minOf(room.maxHeight, (width / shape).roundToInt())
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(room.maxWidth, room.maxHeight) {
            placeable.place((room.maxWidth - width) / HALF, (room.maxHeight - height) / HALF)
        }
    }
