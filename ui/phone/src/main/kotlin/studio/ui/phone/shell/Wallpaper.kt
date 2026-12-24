package studio.ui.phone.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp

/** The launcher and the lock surface can have distinct verified stills. */
public val LocalLockWallpaperImage: ProvidableCompositionLocal<(() -> ImageBitmap?)?> =
    staticCompositionLocalOf { null }

/** Only the image moves. Lock controls retain their original coordinates. */
public val LocalLockWallpaperMotion: ProvidableCompositionLocal<Modifier> = staticCompositionLocalOf { Modifier }

internal data class WallpaperPalette(
    val top: Color,
    val bottom: Color,
    val dim: Color,
    val blur: Dp,
)

internal enum class WallpaperLayer { Home, Locked, Surround }

/** The image slot owns one window-sized decode, shared by all three presentations. */
@Composable
internal fun wallpaper(
    image: () -> ImageBitmap?,
    palette: WallpaperPalette,
    layer: WallpaperLayer,
    depth: @Composable () -> Unit = {},
) {
    val picture = if (layer == WallpaperLayer.Locked) LocalLockWallpaperImage.current ?: image else image
    val bitmap = picture()
    val full = Modifier.fillMaxSize()
    val background =
        when (layer) {
            WallpaperLayer.Surround -> full.blur(palette.blur)
            WallpaperLayer.Locked -> if (bitmap != null) full.then(LocalLockWallpaperMotion.current) else full
            WallpaperLayer.Home -> full
        }
    Box(full) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, modifier = background, contentScale = ContentScale.Crop)
        } else {
            val paint = remember(palette) { Brush.verticalGradient(listOf(palette.top, palette.bottom)) }
            Box(background.background(paint))
        }
        depth()
        if (layer != WallpaperLayer.Home) Box(full.background(palette.dim))
    }
}
