package studio.render.scene3d

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures

@Suppress("MagicNumber") // Pixels, degrees and milliseconds.
internal class PlacePicturesTest {
    private fun pictures(turns: Boolean) =
        PlacePictures(room, turns).apply {
            picture(300, 400)
            go(PlaceView.Inside("a"))
        }

    @Test
    fun aStillStaysAStillWhateverTheHandDoes() {
        val pictures = pictures(turns = false)
        val still = room.stands.first().still
        pictures.turn(80f, 40f)
        pictures.release(200f, 100f)
        assertEquals(still, pictures.sight.value)
        pictures.go(PlaceView.Inside("a"), PlaceLook(120.0, 20.0))
        assertEquals(still, pictures.sight.value)
        pictures.zoom(1.3f)
        assertEquals(PlaceView.Outside, pictures.view.value)
        pictures.zoom(0.5f)
        val into = pictures.view.value as PlaceView.Inside
        assertEquals(room.stands.first { it.id == into.stand }.still, pictures.sight.value)
    }

    @Test
    fun aRoundTurnsToTheSidesAndStaysLevel() {
        val pictures = pictures(turns = true)
        pictures.turn(-60f, 200f)
        val look = pictures.sight.value.look
        assertTrue("$look", look.heading in 10.0..14.0)
        assertEquals(0.0, look.tilt, 0.0)
        pictures.go(PlaceView.Inside("b"), PlaceLook(90.0, 30.0))
        assertEquals(PlaceLook(90.0), pictures.sight.value.look)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aFlickGlidesOnAndRestsWithinHalfASecondWithoutAskingForMoreFrames() =
        runTest {
            val clock = BroadcastFrameClock()
            val pictures = pictures(turns = true)
            val playing = launch(clock) { pictures.play() }
            runCurrent()
            assertFalse(clock.hasAwaiters)
            pictures.release(-150f, 0f)
            runCurrent()
            var frames = 0
            var last = pictures.sight.value.look.heading
            while (clock.hasAwaiters) {
                clock.sendFrame(frames++ * 16_000_000L)
                runCurrent()
                val now = pictures.sight.value.look.heading
                assertTrue("$last to $now", now >= last)
                last = now
            }
            assertTrue("$frames frames to $last", frames in 31..33 && last > 5)
            playing.cancel()
        }
}
