package studio.surfaces.place

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
internal class RoundFrameTest {
    @Test
    fun theMarksLieRightInTheVeryFrameInWhichThePictureChangesItsSize() {
        val stand = StoreRoomPlace.place.stands.first()
        val round = checkNotNull(checkNotNull(stand.pictures).round)
        val image = StoreRoomPlace.image(round.asset.value)
        val math = RoundMath(StoreRoomPlace.scene.stands.first { it.id == stand.id }, image.width, image.height)
        val pictures = PlacePictures(StoreRoomPlace.scene, true).apply { go(PlaceView.Inside(stand.id)) }
        val drawn = mutableListOf<PlaceSight>()
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get()).also(controller.get()::setContentView)
            view.setContent {
                StudioTheme {
                    RoundView(StandShot(round, image, math), pictures, {}, Modifier.fillMaxSize()) {
                        drawn +=
                            it
                    }
                }
            }
            shadowOf(controller.get().mainLooper).idle()
            for (side in listOf(NARROW, WIDE)) {
                val room = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY)
                view.measure(room, MeasureSpec.makeMeasureSpec(TALL, MeasureSpec.EXACTLY))
                view.layout(LEFT, LEFT, side, TALL)
                view.draw(Canvas(Bitmap.createBitmap(side, TALL, Bitmap.Config.ARGB_8888)))
                assertEquals(pictures.sight.value, drawn.last())
            }
        }
        assertNotEquals(drawn.first(), drawn.last(), "the size makes no difference here, so this shows nothing")
    }

    private companion object {
        const val NARROW = 200
        const val WIDE = 360
        const val TALL = 400
        const val LEFT = 0
    }
}
