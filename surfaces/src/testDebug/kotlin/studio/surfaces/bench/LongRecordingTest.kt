package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import kotlin.test.Test
import kotlin.test.assertTrue

/** The picture of a long recording is folded, forty seconds to a row. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LongRecordingTest {
    private val room = SoundLayer(LayerKind.ROOM, 2, 2, AssetId("room"))
    private val bench = SoundBench(AssetId("long"), AssetId("layers"), 100_000L, listOf(room), emptyList())

    /** Silent but for a second in the middle of its second row, from 45 to 46 s. */
    private val picture =
        ImageBitmap(2_000, 3 * 128).also { image ->
            val white = Paint().also { it.color = Color.White }
            Canvas(image).drawRect(Rect(250f, 128f, 300f, 256f), white)
        }

    @Test
    fun underTheLineLiesTheRowInWhichTheRecordingStands() {
        val scene =
            StripScene(bench, listOf(LayerInk(LayerKind.ROOM, picture, Color.White)), Color.Black, Color.Black)
        val reel = Reel(0L)
        fingerScreen({
            Box { Box(Modifier.size(300.dp, 200.dp)) { strip(scene, reel, { Hands() }, Modifier.fillMaxSize()) } }
        }) {
            val seen =
                listOf(5_500L, 45_500L, 85_500L).associateWith { place ->
                    reel.jump(place)
                    pause(50)
                    light(160f, 100f)
                }
            assertTrue(seen.getValue(45_500L) > 0.9f, "the sound of its own second: $seen")
            assertTrue(seen.filterKeys { it != 45_500L }.values.all { it < 0.1f }, "and no other row: $seen")
        }
    }
}
