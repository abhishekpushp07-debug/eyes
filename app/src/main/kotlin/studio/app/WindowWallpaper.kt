package studio.app

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.withContext
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack
import java.io.IOException

internal suspend fun loadWallpaper(
    host: RootHost,
    pack: TitlePack?,
    window: IntSize,
): ImageBitmap? {
    val manifest = pack?.manifest ?: return null
    val asset = manifest.phone.wallpaper ?: return null
    if (window.width < ONE || window.height < ONE) return null
    return withContext(host.graph.dispatchers.io) { host.graph.wallpaper(manifest.id, asset, window) }
}

private fun AppGraph.wallpaper(
    id: TitleId,
    asset: AssetId,
    window: IntSize,
): ImageBitmap? {
    return try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        packs.openAsset(id, asset).getOrNull()?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth < ONE || options.outHeight < ONE) return null
        val source = IntSize(options.outWidth, options.outHeight)
        options.inSampleSize = wallpaperSample(source, window, recovery.rendering.lowQuality)
        options.inJustDecodeBounds = false
        packs.openAsset(id, asset).getOrNull()?.use {
            BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
        }
    } catch (_: IOException) {
        null
    }
}

/** Keep both axes large enough for Crop unless the existing memory ceiling takes precedence. */
internal fun wallpaperSample(
    source: IntSize,
    window: IntSize,
    lowQuality: Boolean,
): Int {
    val cover = minOf(source.width / window.width, source.height / window.height)
    var sample = cover.coerceAtLeast(ONE).takeHighestOneBit()
    val longest = maxOf(source.width, source.height)
    val limit = if (lowQuality) MAX_PIXELS / HALF else MAX_PIXELS
    while ((longest - ONE) / sample >= limit) sample *= HALF
    return sample
}

private const val MAX_PIXELS = 1536
private const val ONE = 1
private const val HALF = 2
