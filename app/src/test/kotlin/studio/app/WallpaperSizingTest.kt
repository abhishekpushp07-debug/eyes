package studio.app

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Source and window dimensions in pixels, plus BitmapFactory sample factors.
internal class WallpaperSizingTest {
    @Test
    fun theSamePictureUsesACloserSampleForTheUnfoldedWindow() {
        val source = IntSize(2048, 3072)
        assertEquals(4, wallpaperSample(source, IntSize(360, 640), false))
        assertEquals(2, wallpaperSample(source, IntSize(960, 720), false))
        assertEquals(1, wallpaperSample(IntSize(360, 640), IntSize(960, 720), false))
    }

    @Test
    fun recoveryAndOversizedSourcesRespectTheDecodeLimitOnEitherAxis() {
        val large = IntSize(1200, 1200)
        assertEquals(4, wallpaperSample(IntSize(2048, 3072), large, true))
        assertEquals(4, wallpaperSample(IntSize(3073, 1024), large, false))
        assertEquals(2, wallpaperSample(IntSize(1024, 3072), large, false))
    }
}
