package studio.app.book3

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.media.bench.BenchSide
import studio.media.bench.benchPair
import studio.media.bench.benchPlayer
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import kotlin.io.path.readBytes
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class BenchFilesTest {
    private val picture = Fixtures.repoRoot().resolve("titles/_fixtures/p62/assets/img/e1/attic-voice.webp")

    /** Three rows. In row n, and only there, column 100 * n is painted from top to bottom, four wide. */
    private fun folded(): ByteArray {
        val image = Bitmap.createBitmap(2000, 128 * 3, Bitmap.Config.ARGB_8888)
        for (y in 0 until image.height) {
            for (x in 0..3) image.setPixel(100 * (y / 128) + x, y, Color.WHITE)
        }
        return ByteArrayOutputStream()
            .also {
                image.compress(
                    Bitmap.CompressFormat.WEBP_LOSSLESS,
                    90,
                    it,
                )
            }.toByteArray()
    }

    private fun Bitmap.painted() =
        (0 until height).map { y -> (0 until width).filter { x -> Color.alpha(getPixel(x, y)) > 200 } }

    @Test
    fun aRowComesOutAloneAndTheWholeComesOutSmall() {
        val bytes = folded()
        val row = assertNotNull(bytes.inputStream().rows(1..1, 1))
        assertEquals(Bitmap.Config.ALPHA_8, row.config, "One byte a pixel")
        assertEquals(2000 to 128, row.width to row.height)
        assertEquals(setOf(listOf(100, 101, 102, 103)), row.painted().toSet())
        val small = assertNotNull(bytes.inputStream().rows(0..2, 2))
        assertEquals(1000 to 192, small.width to small.height)
        assertEquals(
            listOf(listOf(0, 1), listOf(50, 51), listOf(100, 101)),
            listOf(10, 74, 138).map { small.painted()[it] },
        )
    }

    @Test
    fun whatIsNoPictureOrLiesBelowItIsNothing() {
        assertNull(folded().inputStream().rows(3..3, 1))
        val torn = runCatching { "no picture".encodeToByteArray().inputStream().rows(0..0, 1) }
        assertNull(torn.getOrNull())
    }

    @Test
    fun aPictureOfTheToolsIsReadAsTheMaskItIs() {
        val mask = assertNotNull(picture.readBytes().inputStream().rows(0..0, 1))
        val columns = mask.painted().flatten().toSet()
        assertEquals(true, columns.isNotEmpty() && columns.max() < 14_000 / 20, "Fourteen seconds are 700 columns")
    }

    /** A pulled plug or a call: the title gives no sound away, and the page must hear of it. */
    @Test
    fun whoeverGetsNoSoundFromTheTitleTellsThePage() =
        runBlocking {
            val phone = RuntimeEnvironment.getApplication()
            val room = listOf(SoundLayer(LayerKind.ROOM, 2, 2, AssetId("r")))
            val bench = SoundBench(AssetId("a"), AssetId("a-layers"), 9_000, room, emptyList())
            val voice = BenchVoice(benchPlayer(phone, { null }) { _, _ -> null }, bench, 0L)
            val turns = BenchTurns(benchPair(phone, { null }) { _, _ -> null }, bench to 0L, bench to 0L)
            assertEquals(listOf(false, false), listOf(voice.mute.first(), turns.mute.first()))
            voice.play()
            turns.play()
            assertEquals(listOf(true, true), listOf(voice.mute.first(), turns.mute.first()))
            voice.close()
            turns.close()
        }

    @Test
    fun everyChannelStandsWhereItsLayerPutsIt() {
        val layers =
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 1, AssetId("v")),
                SoundLayer(LayerKind.BEHIND, 3, 3, AssetId("b")),
            )
        val bench = SoundBench(AssetId("note"), AssetId("note-layers"), 20_000, layers, emptyList())
        assertEquals(listOf(BenchSide.LEFT, BenchSide.RIGHT, null, BenchSide.MIDDLE, null), bench.sound().sides)
        assertEquals(AssetId("note-layers"), bench.sound().file)
        assertEquals(listOf(70, 70, 0, 20, 0), bench.levels(Bench.Mix(voice = 70, room = 90, behind = 20)).toList())
    }
}
