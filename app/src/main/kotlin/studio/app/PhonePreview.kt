package studio.app

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.layout.PhoneFrame
import java.io.IOException

@Composable
internal fun PhonePreview(
    name: String,
    opening: Boolean,
    wallpaper: (() -> ImageBitmap?)?,
    settings: () -> Unit,
) {
    PhoneFrame(wallpaper = { Backdrop(wallpaper?.invoke()) }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Backdrop(wallpaper?.invoke())
            Box(Modifier.matchParentSize().background(Studio.colors.scrim))
            Column(
                Modifier.background(Studio.colors.surface1, Studio.shapes.card).padding(Studio.dimens.space24),
                verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (name.isNotEmpty()) Text(name, style = Studio.type.title)
                if (opening) {
                    BootProgress()
                } else {
                    Text("Locked", style = Studio.type.meta)
                    if (soloTitle == null) QuietButton("Settings", settings)
                }
            }
        }
    }
}

@Composable
private fun Backdrop(image: ImageBitmap?) {
    if (image != null) {
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface2))
    }
}

@Composable
private fun BootProgress() {
    val show by produceState(false) {
        delay(PROGRESS_DELAY_MS)
        value = true
    }
    if (show) {
        Text(
            "Opening…",
            Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            Studio.type.meta,
        )
    }
}

internal suspend fun loadWallpaper(
    host: RootHost,
    pack: TitlePack?,
): ImageBitmap? {
    val manifest = pack?.manifest ?: return null
    val asset = manifest.phone.wallpaper ?: return null
    return withContext(host.graph.dispatchers.io) { host.graph.wallpaper(manifest.id, asset) }
}

private fun AppGraph.wallpaper(
    id: TitleId,
    asset: AssetId,
): ImageBitmap? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        packs.openAsset(id, asset).getOrNull()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val extent = maxOf(bounds.outHeight, bounds.outWidth)
        val limit = if (recovery.rendering.lowQuality) MAX_PIXELS / HALF else MAX_PIXELS
        val size = BitmapFactory.Options()
        while (extent / size.inSampleSize.coerceAtLeast(ONE) > limit) {
            size.inSampleSize = size.inSampleSize.coerceAtLeast(ONE) * HALF
        }
        packs.openAsset(id, asset).getOrNull()?.use {
            BitmapFactory.decodeStream(it, null, size)?.asImageBitmap()
        }
    } catch (_: IOException) {
        null
    }

private const val PROGRESS_DELAY_MS = 600L
private const val MAX_PIXELS = 1536
private const val ONE = 1
private const val HALF = 2
