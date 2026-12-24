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
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.render.fx.Effects
import studio.render.fx.depth.DepthParams
import studio.render.fx.depth.ImageSurface
import studio.render.fx.fx
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.effects.GlassBackdrop
import studio.ui.kit.effects.glass
import studio.ui.kit.layout.PhoneFrame
import java.io.IOException

internal class LockWallpaper(
    val image: ImageBitmap,
    val depth: ImageBitmap?,
)

@Composable
internal fun PhonePreview(
    name: String,
    opening: Boolean,
    wallpaper: (() -> LockWallpaper?)?,
    settings: () -> Unit,
) {
    val layers = wallpaper?.invoke()
    val image = layers?.image
    PhoneFrame(wallpaper = { Backdrop(image) }) {
        if (opening || layers == null) {
            Backdrop(image)
            PreviewCard(name, opening, settings)
        } else {
            // The loaded wallpaper replaces the placeholder in a fresh, settled recording.
            key(image) {
                GlassBackdrop(
                    layers.motion(),
                    background = { Backdrop(image) },
                ) { PreviewCard(name, opening, settings) }
            }
        }
    }
}

internal fun LockWallpaper.motion(): Modifier {
    val map = depth ?: return Modifier
    return Modifier.composed {
        val metrics = LocalMetrics.current
        val params =
            remember(image, map, metrics) {
                DepthParams(image.asAndroidBitmap(), map.asAndroidBitmap(), ImageSurface.WALLPAPER, gesture = {
                    metrics?.pressed == true
                })
            }
        Modifier.fx(Effects.DEPTH, params)
    }
}

@Composable
private fun PreviewCard(
    name: String,
    opening: Boolean,
    settings: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().background(Studio.colors.scrim))
        val progress = opening && progressDue()
        if (opening && !progress && name.isEmpty()) return@Box
        val shape = Studio.shapes.card
        val panel =
            if (opening) {
                Modifier.background(
                    Studio.colors.surface1,
                    shape,
                )
            } else {
                Modifier.clip(shape).glass(CARD)
            }
        Column(
            panel.padding(Studio.dimens.space24),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (name.isNotEmpty()) Text(name, style = Studio.type.title)
            if (opening) {
                if (progress) BootProgress()
            } else {
                Text("Locked", style = Studio.type.meta)
                if (soloTitle == null) QuietButton("Settings", settings)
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
private fun progressDue(): Boolean {
    val show by produceState(false) {
        delay(PROGRESS_DELAY_MS)
        value = true
    }
    return show
}

@Composable
private fun BootProgress() {
    Text(
        "Opening…",
        Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        Studio.type.meta,
    )
}

internal suspend fun loadWallpaper(
    host: RootHost,
    pack: TitlePack?,
): LockWallpaper? {
    val manifest = pack?.manifest ?: return null
    val asset = manifest.phone.lockWallpaper ?: manifest.phone.wallpaper ?: return null
    return withContext(host.graph.dispatchers.io) {
        val image = host.graph.wallpaper(manifest.id, asset) ?: return@withContext null
        val hash = pack.assets["${asset.value}.depth"]
        val low = host.graph.recovery.rendering.lowQuality || host.preferences.value.reduceMotion
        val depth = if (hash == null || low) null else host.graph.wallpaper(manifest.id, asset, ContentHash(hash))
        LockWallpaper(image, depth)
    }
}

private fun AppGraph.wallpaper(
    id: TitleId,
    asset: AssetId,
    depth: ContentHash? = null,
): ImageBitmap? {
    fun open() =
        if (depth == null) {
            packs.openAsset(id, asset).getOrNull()
        } else {
            (packs as? AssetPackSource)?.openDepth(id, asset, depth)?.getOrNull()
        }
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val extent = maxOf(bounds.outHeight, bounds.outWidth)
        val limit = if (recovery.rendering.lowQuality) MAX_PIXELS / HALF else MAX_PIXELS
        val size = BitmapFactory.Options()
        while (extent / size.inSampleSize.coerceAtLeast(ONE) > limit) {
            size.inSampleSize = size.inSampleSize.coerceAtLeast(ONE) * HALF
        }
        open()?.use {
            BitmapFactory.decodeStream(it, null, size)?.asImageBitmap()
        }
    } catch (_: IOException) {
        null
    }
}

private const val CARD = 1
private const val PROGRESS_DELAY_MS = 600L
private const val MAX_PIXELS = 1536
private const val ONE = 1
private const val HALF = 2
