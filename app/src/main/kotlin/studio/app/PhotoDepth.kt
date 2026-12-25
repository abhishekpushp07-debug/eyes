package studio.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import studio.apps.chat.media.LocalPhotoAtRest
import studio.apps.chat.media.LocalPhotoViewer
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.platform.AssetPackSource
import studio.render.fx.Effects
import studio.render.fx.LocalFxAllowance
import studio.render.fx.depth.DepthParams
import studio.render.fx.depth.ImageSurface
import studio.render.fx.depth.LocalTilt
import studio.render.fx.fx
import studio.render.fx.governor.Allowance
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import java.io.IOException
import java.io.InputStream

/** The photo keeps its reserved bounds. Only its fitted pixels move, never the region controls. */
@Composable
internal fun LoadedPhoto(
    loaded: State<Bitmap?>,
    modifier: Modifier,
    description: String?,
    depthMap: @Composable () -> Bitmap?,
) {
    val bitmap = loaded.value
    if (bitmap == null) {
        Box(modifier)
        return
    }
    val atRest = LocalPhotoAtRest.current
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    if (atRest == null) {
        // A bubble and a tile are filled to the edge. The viewer shows the whole picture, a scanned page too.
        val scale = if (LocalPhotoViewer.current) ContentScale.Fit else ContentScale.Crop
        Image(image, description, modifier, contentScale = scale)
        return
    }
    val depth = if (allowDepth()) depthMap() else null
    Box(modifier, contentAlignment = Alignment.Center) {
        val fitted = Modifier.aspectRatio(bitmap.width.toFloat() / bitmap.height)
        val drawing =
            if (depth == null) {
                fitted
            } else {
                val params =
                    remember(bitmap, depth, atRest) {
                        DepthParams(bitmap, depth, ImageSurface.VIEWER, gesture = { !atRest() })
                    }
                fitted.fx(Effects.DEPTH, params)
            }
        Image(image, description, drawing)
    }
}

@Composable
private fun allowDepth(): Boolean =
    !Studio.reduceMotion &&
        LocalDeviceTier.current != DeviceTier.LOW &&
        Allowance(LocalFxAllowance.current).depth &&
        LocalTilt.current != null

/** Only [AssetPackSource.openDepth] resolves the dotted sidecar, using the verified base key. */
internal fun TitlePack.depthHash(asset: AssetId): ContentHash? =
    try {
        assets["${asset.value}.depth"]?.let(::ContentHash)
    } catch (_: IllegalArgumentException) {
        null
    }

/** Size the bitmap before allocating. A missing or unreadable sidecar leaves the still intact. */
internal fun sampledBitmap(
    limit: Int,
    open: () -> InputStream?,
): Bitmap? {
    require(limit >= ONE)
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth < ONE || bounds.outHeight < ONE) return null
        val extent = maxOf(bounds.outHeight, bounds.outWidth)
        val size = BitmapFactory.Options().apply { inSampleSize = ONE }
        while (extent > limit.toLong() * size.inSampleSize) size.inSampleSize *= HALF
        open()?.use { BitmapFactory.decodeStream(it, null, size) }
    } catch (_: IOException) {
        null
    }
}

private const val ONE = 1
private const val HALF = 2
