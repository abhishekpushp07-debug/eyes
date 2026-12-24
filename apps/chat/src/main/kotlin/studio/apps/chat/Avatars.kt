package studio.apps.chat

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import studio.apps.chat.list.ThreadLabel
import studio.kernel.AssetId
import studio.kernel.Graphemes
import studio.script.model.ThreadKind

private const val FIRST = 1

private data class AvatarRequest(
    val asset: AssetId,
    val pixels: Int,
)

/** Each title creates its own cache. The backing image slot handles decoding off the UI thread. */
@Stable
internal class Avatars(
    maxPixels: Int,
    private val load: suspend (AssetId, Int) -> ImageBitmap?,
) {
    private val cache =
        object : LruCache<AvatarRequest, ImageBitmap>(maxPixels.coerceAtLeast(FIRST)) {
            override fun sizeOf(
                key: AvatarRequest,
                value: ImageBitmap,
            ): Int = value.width * value.height
        }

    suspend fun get(
        label: ThreadLabel,
        pixels: Int,
    ): ImageBitmap? {
        val asset = label.avatar ?: return null
        if (label.kind == ThreadKind.UNKNOWN_NUMBER || pixels < FIRST) return null
        val request = AvatarRequest(asset, pixels)
        return cache.get(request) ?: load(asset, pixels)?.also { cache.put(request, it) }
    }
}

@Composable
internal fun chatAvatar(
    label: ThreadLabel,
    size: Dp,
    images: Avatars,
    initial: @Composable (String) -> Unit,
) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        key(images, label.id, label.avatar, label.kind, pixels) {
            val bitmap by produceState<ImageBitmap?>(initialValue = null) { value = images.get(label, pixels) }
            val current = bitmap
            if (current == null) {
                val text =
                    if (label.kind ==
                        ThreadKind.UNKNOWN_NUMBER
                    ) {
                        ""
                    } else {
                        Graphemes.take(label.title.trim(), FIRST)
                    }
                initial(text)
            } else {
                Image(current, contentDescription = null, Modifier.size(size), contentScale = ContentScale.Crop)
            }
        }
    }
}
