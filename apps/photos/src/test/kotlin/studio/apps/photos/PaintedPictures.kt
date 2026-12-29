package studio.apps.photos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot

private const val TURN = 360

/** Every file name is a small landscape of its own, so that a wrong or a cut picture is seen at once. */
@Suppress("MagicNumber") // Proportions and colours of the painting.
internal object PaintedPictures : PhotoSlot, PhotoServices {
    override val images: PhotoSlot get() = this

    override fun thumbnailSize(bounds: IntSize) = bounds.takeIf { it.width > 0 }

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ) = window

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    @Composable
    override fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        val (width, height) =
            asset.ref.aspect
                .split(':')
                .map(String::toFloat)
        val hue = Math.floorMod(asset.ref.id.hashCode() * 37, TURN).toFloat()
        val said =
            if (contentDescription ==
                null
            ) {
                Modifier
            } else {
                Modifier.semantics { this.contentDescription = contentDescription }
            }
        Box(modifier.then(said), Alignment.Center) {
            Canvas(Modifier.aspectRatio(width / height, matchHeightConstraintsFirst = height > width)) {
                val sky = listOf(Color.hsv(hue, 0.35f, 0.95f), Color.hsv((hue + 40) % TURN, 0.5f, 0.7f))
                drawRect(Brush.verticalGradient(sky))
                drawCircle(
                    Color.hsv(hue, 0.1f, 1f),
                    size.minDimension / 9,
                    Offset(
                        size.width * 0.7f,
                        size.height * 0.25f,
                    ),
                )
                val ground = size.height * 0.62f
                drawRect(Color.hsv(hue, 0.6f, 0.35f), Offset(0f, ground), Size(size.width, size.height - ground))
                val door = Size(size.width * 0.16f, size.height * 0.34f)
                drawRect(
                    Color.hsv((hue + 180) % TURN, 0.5f, 0.3f),
                    Offset(
                        size.width * 0.2f,
                        ground - door.height * 0.6f,
                    ),
                    door,
                )
            }
        }
    }
}
