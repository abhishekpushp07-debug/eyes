package studio.ui.phone.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.layout.toEdges

/** The launcher and the lock surface can have distinct verified stills. */
public val LocalLockWallpaperImage: ProvidableCompositionLocal<(() -> ImageBitmap?)?> =
    staticCompositionLocalOf { null }

/** Only the image moves. Lock controls retain their original coordinates. */
public val LocalLockWallpaperMotion: ProvidableCompositionLocal<Modifier> = staticCompositionLocalOf { Modifier }

@Immutable
internal data class WallpaperPalette(
    val top: Color,
    val bottom: Color,
    val dim: Color,
    val blur: Dp,
)

private const val BLUR = 20
private const val CLEAR = 0f
private const val COVERED = 1f

@Composable
internal fun phoneWallpaperPalette(dim: Color = Studio.colors.scrim): WallpaperPalette {
    val colors = Studio.colors
    return WallpaperPalette(colors.surface3, colors.surface0, dim, BLUR.dp)
}

/** What the whole page of the phone stands on. */
internal val LocalPhoneGround = staticCompositionLocalOf<@Composable () -> Unit> { {} }

/** The home wallpaper fills the glass, also behind the status line and the bars. An open app covers it. */
@Composable
internal fun phoneGround(
    covered: () -> Float,
    wallpaper: @Composable () -> Unit,
) {
    val page = Studio.colors.surface0
    val ground =
        Modifier.toEdges().fillMaxSize().drawWithContent {
            val cover = covered().coerceIn(CLEAR, COVERED)
            if (cover < COVERED) drawContent()
            drawRect(page, alpha = cover)
        }
    Box(ground) { wallpaper() }
}

internal enum class WallpaperLayer { Home, Locked, Surround }

/** The image slot owns one window-sized decode, shared by all three presentations. */
@Composable
internal fun wallpaper(
    image: () -> ImageBitmap?,
    palette: WallpaperPalette,
    layer: WallpaperLayer,
    depth: @Composable () -> Unit = {},
) {
    val picture = if (layer == WallpaperLayer.Home) image else LocalLockWallpaperImage.current ?: image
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
