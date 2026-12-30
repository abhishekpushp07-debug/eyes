package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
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

    /** Read sign by sign: each sign is painted as a block in a red of its own. */
    @Test
    fun theTimeOverTheLineIsTheTimeUnderIt() {
        val signs = "0123456789:."
        val ink = Ink()
        var place by mutableStateOf(START)
        fingerScreen({
            val measurer = rememberTextMeasurer()
            val figures =
                remember(measurer) {
                    Figures { sign ->
                        val red = Color((signs.indexOf(sign) + 1f) / signs.length, 0f, 0f)
                        measurer.measure(sign, TextStyle(color = red, background = red, fontSize = 24.sp))
                    }
                }
            Box {
                Box(Modifier.size(200.dp, 40.dp).then(ink.taken).drawBehind { with(figures) { write(place, 100f) } })
            }
        }) {
            for ((ms, said) in listOf(
                5_180L to "0:05.1",
                59_900L to "0:59.9",
                83_400L to "1:23.4",
                612_390L to "10:12.3",
            )) {
                place = ms
                ink.again()
                pause(32)
                val row =
                    (0 until 200).map { x ->
                        val here = ink[x, 12]
                        signs.getOrNull((here.red * signs.length).roundToInt() - 1).takeIf { here.alpha > 0.9f }
                    }
                val inside = row.windowed(3).filter { it.distinct().size == 1 }.mapNotNull { it.first() }
                val read = inside.fold("") { text, sign -> if (text.endsWith(sign)) text else text + sign }
                assertEquals(said, read)
            }
        }
    }

    /** The compiler and the phone let such a recording through, so the page must stand it. */
    @Test
    fun aVeryShortRecordingOpensToo() {
        val short = SoundBench(AssetId("short"), AssetId("layers"), 150L, listOf(room), emptyList())
        assertTrue(short.valid())
        val scene = StripScene(short, listOf(LayerInk(LayerKind.ROOM, picture, Color.White)), Color.Black, Color.Black)
        fingerScreen({
            Box { Box(Modifier.size(300.dp, 200.dp)) { strip(scene, Reel(0L), { Hands() }, Modifier.fillMaxSize()) } }
        }) { pause(50) }
    }
}
