package studio.surfaces.place

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import studio.ui.testkit.hardwareFrame
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@Suppress("MagicNumber") // Pixels of a screen, metres and shapes of a picture.
@RunWith(RobolectricTestRunner::class)
internal class RoundFrameTest {
    private val drawn = mutableListOf<PlaceSight>()
    private val touched = mutableListOf<List<String>>()

    private fun open(
        id: String,
        turns: Boolean,
        strip: ImageBitmap? = null,
        play: ComposeView.(PlacePictures) -> Unit,
    ) {
        val shots =
            checkNotNull(
                StoreRoomPlace.place.stands
                    .first { it.id == id }
                    .pictures,
            )
        val picture = if (turns) checkNotNull(shots.round) else shots.still
        val image = strip ?: StoreRoomPlace.image(picture.asset.value)
        val math = RoundMath(StoreRoomPlace.scene.stands.first { it.id == id }, image.width, image.height)
        val pictures = PlacePictures(StoreRoomPlace.scene, turns).apply { go(PlaceView.Inside(id)) }
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get()).also(controller.get()::setContentView)
            val shot = StandShot(picture, image, math.takeIf { turns })
            view.setContent {
                StudioTheme(dark = true) {
                    Box(Modifier.hardwareFrame()) {
                        RoundView(shot, pictures, { touched += it }, Modifier.fillMaxSize()) { drawn += it }
                    }
                }
            }
            shadowOf(controller.get().mainLooper).idle()
            view.play(pictures)
        }
    }

    private fun ComposeView.frame(
        width: Int,
        height: Int,
    ): Bitmap {
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(START, START, width, height)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    @Test
    fun theMarksLieRightInTheVeryFrameInWhichThePictureChangesItsSize() {
        open("a", turns = true) { pictures ->
            for (side in listOf(200, 360)) {
                frame(side, 400)
                assertEquals(pictures.sight.value, drawn.last())
            }
        }
        assertNotEquals(drawn.first(), drawn.last(), "the size makes no difference here, so this shows nothing")
    }

    @Test
    fun aRoundIsWideOnAWideScreenAndAStillKeepsItsShape() {
        for ((turns, shape) in mapOf(true to 2.0, false to 0.75)) {
            open("b", turns) { pictures ->
                frame(1000, 400)
                assertEquals(shape, pictures.sight.value.aspect, 0.01, "turns: $turns")
            }
        }
    }

    /** Only the canvas of a real phone softens the edges of the facets. The seam lies behind the stand. */
    @Test
    fun theGroundNeverShinesThroughBetweenTwoFacets() {
        val white = Bitmap.createBitmap(2880, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val ahead =
            StoreRoomPlace.scene.stands
                .first { it.id == "b" }
                .facing
        open("b", turns = true, strip = white.asImageBitmap()) { pictures ->
            for ((width, height) in listOf(360 to 361, 360 to 278, 720 to 722)) {
                for (turned in listOf(0.0, 7.3, 90.0, 180.0, 183.1)) {
                    pictures.go(PlaceView.Inside("b"), PlaceLook(ahead + turned))
                    val seen =
                        IntArray(
                            width * height,
                        ).also { frame(width, height).getPixels(it, 0, width, 0, 0, width, height) }
                    assertEquals(255, seen.minOf(Color::green), "$width x $height, turned by $turned")
                }
            }
        }
    }

    /** A region shrinks with its picture, a finger does not. */
    @Test
    fun onASmallPictureACrossIsStillAsLargeAsAFinger() {
        open("b", turns = false) { pictures ->
            frame(150, 200)
            val cross = StoreRoomPlace.scene.holds.first { it.id == "crate-a" }
            val at = checkNotNull(pictures.sight.value.project(cross.at))
            for (aside in listOf(18f, 40f)) {
                val start = SystemClock.uptimeMillis()
                for (deed in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val (x, y) = at.x.toFloat() * 150 - aside to at.y.toFloat() * 200
                    dispatchTouchEvent(MotionEvent.obtain(start, start + deed, deed, x, y, START))
                }
                // A second touch could still make it a double tap.
                shadowOf(context.mainLooper).idleFor(Duration.ofSeconds(1))
            }
        }
        assertEquals(listOf(true, false), touched.map { "crate-a" in it })
    }

    private companion object {
        const val START = 0
    }
}
