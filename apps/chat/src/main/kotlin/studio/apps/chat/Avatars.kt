package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import kotlin.math.roundToInt

private const val AVATAR_SCALE = 2
private const val LIMIT_PX = 4096
private const val EMPTY = 0

/** Keep a stable initial under the title slot until its cached image is ready. */
@Composable
internal fun chatAvatar(
    images: ImageSlot,
    asset: PhoneImage,
    fallback: @Composable () -> Unit,
) {
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onSizeChanged { bounds = it }) {
        fallback()
        val side = with(LocalDensity.current) { minOf(bounds.width, bounds.height).toDp().value.roundToInt() }
        if (side > EMPTY) {
            val pixels = side.coerceAtMost(LIMIT_PX / AVATAR_SCALE) * AVATAR_SCALE
            images.Image(asset, IntSize(pixels, pixels), Modifier.matchParentSize(), null)
        }
    }
}
