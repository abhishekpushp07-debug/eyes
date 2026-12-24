package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import studio.ui.kit.effects.GlassWallpaper
import studio.ui.kit.layout.PhoneFrame
import studio.ui.phone.cards.LocalCardReveals
import studio.ui.phone.cards.cardReveals
import studio.ui.phone.notify.LocalNoticeIcons
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.LocalArgumentLinks

@Composable
internal fun installedFrame(
    surfaces: InstalledSurfaces,
    image: () -> ImageBitmap?,
    palette: WallpaperPalette,
    signal: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val installation = surfaces.installation
    val emit by rememberUpdatedState(signal)
    val rewards = remember(installation) { installation.cardReveals { emit(it) } }
    LaunchedEffect(rewards) { rewards?.observe() }
    CompositionLocalProvider(
        LocalCardReveals provides rewards,
        LocalArgumentLinks provides surfaces.arguments,
        LocalNoticeIcons provides (surfaces.mount.host.services as? ImageServices)?.images,
    ) {
        val locked by remember(surfaces.mount) { derivedStateOf { surfaces.mount.controller.state.locked } }
        val picture = if (locked) LocalLockWallpaperImage.current ?: image else image
        PhoneFrame(wallpaper = { wallpaper(image, palette, WallpaperLayer.Home) }) {
            // Use the correct still, never the lock sensor transform or the scrolling page.
            GlassWallpaper(picture, { still -> wallpaper({ still }, palette, WallpaperLayer.Home) }, content)
        }
    }
}
