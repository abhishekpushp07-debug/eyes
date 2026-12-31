package studio.surfaces.compare

import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import studio.script.model.LexKeys
import studio.ui.kit.Studio

/** Read-only view for an already revealed pair, sharing the divider and gestures of a live prompt. */
@Composable
public fun comparePictures(
    description: String,
    modifier: Modifier = Modifier,
    pictures: () -> Pair<ImageBitmap, ImageBitmap>,
) {
    val (earlier, later) = remember(pictures) { pictures() }
    val lex = Studio.lexicon
    val labels =
        CompareLabels(
            lex.text(LexKeys.COMPARE_DIVIDER),
            lex.text(LexKeys.COMPARE_HOLD),
            lex.text(LexKeys.COMPARE_EARLIER),
            description,
        )
    val pose = remember(earlier, later) { mutableStateOf(SharedTransform(ONE, ImagePoint(ZERO_F, ZERO_F))) }
    val images = remember(pose) { CompareImages(earlier, later, pose, mutableStateOf(null)) }
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    images.zoomableComparison(labels, style, {}, modifier)
}

@Composable
internal fun CompareImages.zoomableComparison(
    labels: CompareLabels,
    style: TextStyle,
    tap: (ImagePoint) -> Unit,
    frame: Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val gestures =
        rememberTransformableState { centroid, zoom, pan, _ ->
            if (size.width > ZERO && size.height > ZERO) {
                val center =
                    if (centroid.isSpecified) {
                        ImagePoint(centroid.x / size.width - CENTER, centroid.y / size.height - CENTER)
                    } else {
                        ImagePoint(ZERO_F, ZERO_F)
                    }
                transform.value = transform.value.change(zoom, pan.x / size.width, pan.y / size.height, center)
            }
        }
    // Whole pictures have nowhere to go: one finger on them moves the page they lie on.
    val hands = Modifier.transformable(gestures, canPan = { transform.value.scale > ONE })
    compareSurface(labels, style, tap, frame.onSizeChanged { size = it }.then(hands))
}

internal fun SharedTransform.change(
    zoom: Float,
    dx: Float,
    dy: Float,
    center: ImagePoint,
): SharedTransform {
    val next = (scale * zoom).coerceIn(ONE, MAX_ZOOM)
    val limit = (next - ONE) / HALF
    val x = (center.x + (pan.x - center.x) * next / scale + dx).coerceIn(-limit, limit)
    val y = (center.y + (pan.y - center.y) * next / scale + dy).coerceIn(-limit, limit)
    return SharedTransform(next, ImagePoint(x, y))
}

private const val ZERO = 0
private const val ZERO_F = 0f
private const val ONE = 1f
private const val HALF = 2f
private const val MAX_ZOOM = 4f
private const val CENTER = 0.5f
