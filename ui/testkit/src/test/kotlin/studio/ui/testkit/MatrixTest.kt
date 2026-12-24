package studio.ui.testkit

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MatrixTest {
    @Test
    fun twoThemesAndTwoScalesProduceFourSeparateGoldens() {
        val images =
            Shot.matrix("matrix", devices = listOf(device)) {
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0), contentAlignment = Alignment.Center) {
                    Text("Studio")
                }
            }
        assertEquals(FOUR, images.distinct().size)
        assertTrue(images.all { it.isFile && it.length() > START })
        assertEquals(
            setOf("night-1.0", "night-1.3", "notnight-1.0", "notnight-1.3"),
            images.map { it.nameWithoutExtension.substringAfter("dp-h${HEIGHT}dp-") }.toSet(),
        )
    }

    @Test
    fun threeFixedTimesProduceThreeDifferentFrames() {
        val images =
            Shot.frames("box", listOf(START, MIDDLE, FINISH), device) { clock ->
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    val offset = OFFSET * clock.progress(Studio.motion.pinDrop.spec)
                    Box(Modifier.offset(x = offset.dp).size(SIZE.dp).background(Studio.colors.accent))
                }
            }
        val frames = images.map { requireNotNull(BitmapFactory.decodeFile(it.path)) }
        assertEquals(THREE, frames.size)
        frames.forEachIndexed { index, first ->
            for (second in frames.drop(index.inc())) assertFalse(first.sameAs(second))
        }
    }

    @Test
    fun comparisonAcceptsExactlyOnePixelInAThousand() {
        assertTrue(withinTolerance(ONE, THOUSAND))
        assertFalse(withinTolerance(ONE, THOUSAND.dec()))
    }

    private companion object {
        const val WIDTH = 144
        const val HEIGHT = 64
        const val SIZE = 32
        const val OFFSET = 100
        const val START = 0L
        const val MIDDLE = 100L
        const val FINISH = 300L
        const val ONE = 1
        const val THREE = 3
        const val FOUR = 4
        const val THOUSAND = 1_000
        val device = ShotConfig(WIDTH, HEIGHT)
    }
}
