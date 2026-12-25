// Sample text, colors, dimensions and frozen times are isolated from the private title.
@file:Suppress("MagicNumber")

package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class NoticeScene { STACK, BANNER, LEADING, BURST, REMINDER, MISSED, HOLD, CONTINUE }

internal data class NoticeSample(
    val scene: NoticeScene,
    val config: ShotConfig,
)

internal fun noticeSamples(): List<NoticeSample> =
    buildList {
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            val small = ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT)
            NoticeScene.entries.forEach { add(NoticeSample(it, tall)) }
            listOf(NoticeScene.STACK, NoticeScene.BURST, NoticeScene.CONTINUE).forEach { add(NoticeSample(it, small)) }
        }
    }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NotifyShotsTest {
    @Test
    fun rendersEveryViewportAndThemeWithoutBlankFrames() {
        val matrix = noticeSamples()
        assertEquals(22, matrix.distinct().size)
        val sample = mutableStateOf(matrix.first())
        withShell({
            val density = Density(1f, sample.value.config.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                StudioTheme(arrivalTitle.manifest.phone, dark = sample.value.config.dark) {
                    ArrivalExamples.scene(sample.value.scene, arrivalTheme())
                }
            }
        }) { view ->
            for (next in matrix) {
                sample.value = next
                view.settleShell()
                val config = next.config
                view.resizeShell(config.widthDp, config.heightDp)
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(bitmap))
                    val pixels = (0 until view.height step 4).map { bitmap.getPixel(view.width / 2, it) }
                    assertTrue(pixels.distinct().size > 1, "Blank frame for $next")
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }
}
