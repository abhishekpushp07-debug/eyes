package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.LocalLockWallpaperImage
import studio.ui.phone.shell.LocalLockWallpaperMotion
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.WallpaperPalette
import studio.ui.phone.shell.wallpaper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// Sample points are inside the view, away from rounded device corners.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WallpaperShotsTest {
    @Test
    fun bitmapReplacesGradientAndLockDimsTheSharedImage() {
        val palette = WallpaperPalette(Color.Red, Color.Blue, Color.Black.copy(alpha = .5f), 8.dp)
        val asset = Bitmap.createBitmap(10, 20, Bitmap.Config.ARGB_8888)
        asset.eraseColor(android.graphics.Color.WHITE)
        val layer = mutableStateOf(WallpaperLayer.Home)
        val source = mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        var draws = 0
        val motion =
            Modifier.drawWithContent {
                draws++
                drawContent()
            }
        withShell({
            CompositionLocalProvider(LocalLockWallpaperMotion provides motion) {
                wallpaper({ source.value }, palette, layer.value)
            }
        }) { view ->
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val target = Canvas(frame)
            view.draw(target)
            assertNotEquals(frame.getPixel(20, 20), frame.getPixel(20, frame.height - 20))
            source.value = asset.asImageBitmap()
            view.settleShell()
            view.shellNodes()
            view.draw(target)
            assertEquals(android.graphics.Color.WHITE, frame.getPixel(20, frame.height - 20))
            assertEquals(0, draws)
            layer.value = WallpaperLayer.Locked
            view.settleShell()
            view.shellNodes()
            view.draw(target)
            assertTrue(draws > 0)
            assertNotEquals(android.graphics.Color.WHITE, frame.getPixel(20, frame.height - 20))
        }
    }

    @Test
    fun aDistinctLockImageNeverReplacesTheHomeWallpaper() {
        val palette = WallpaperPalette(Color.White, Color.Black, Color.Transparent, 8.dp)

        fun solid(color: Int) =
            Bitmap.createBitmap(10, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.asImageBitmap()
        val lock = solid(android.graphics.Color.BLUE)
        val home = solid(android.graphics.Color.RED)
        val layer = mutableStateOf(WallpaperLayer.Locked)
        withShell({
            CompositionLocalProvider(LocalLockWallpaperImage provides { lock }) {
                wallpaper({ home }, palette, layer.value)
            }
        }) { view ->
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val target = Canvas(frame)
            for (surface in listOf(WallpaperLayer.Locked, WallpaperLayer.Home, WallpaperLayer.Locked)) {
                layer.value = surface
                view.settleShell()
                view.shellNodes()
                view.draw(target)
                val expected =
                    if (surface ==
                        WallpaperLayer.Locked
                    ) {
                        android.graphics.Color.BLUE
                    } else {
                        android.graphics.Color.RED
                    }
                assertEquals(expected, frame.getPixel(20, 20))
            }
        }
    }
}
