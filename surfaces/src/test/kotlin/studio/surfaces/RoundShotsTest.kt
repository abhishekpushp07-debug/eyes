package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.surfaces.place.PlaceMarks
import studio.surfaces.place.RoundMath
import studio.surfaces.place.RoundView
import studio.surfaces.place.StandShot
import studio.surfaces.place.marks
import studio.surfaces.place.point
import studio.surfaces.place.rememberMarkPen
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RoundShotsTest {
    private val place = StoreRoomPlace.place
    private val scene = StoreRoomPlace.scene
    private val chosen = PlaceMarks(chosen = point("crate"))
    private val tape =
        PlaceMarks(tape = listOf(point("crate-a"), point("crate-b")), reading = reading("crate-a", "crate-b"))

    /** Read from the room, so that no picture shows a length that is not there. */
    private fun reading(vararg ends: String) =
        "${checkNotNull(Places.reading(place, ends.first(), ends.last())).centimetres} cm"

    private fun point(id: String) =
        (place.things.spots.associate { it.id to it.at } + place.things.tape.associate { it.id to it.at })
            .getValue(id)
            .let(place::point)

    @Test
    fun aStillWithASelectionAndWithTheTape() {
        shoot("place-still-chosen", null, chosen)
        shoot("place-still-tape", null, tape)
    }

    @Test
    fun aRoundWithASelectionAndWithTheTape() {
        shoot("place-round-chosen", PlaceLook(FACING), chosen)
        shoot("place-round-tape", PlaceLook(FACING + ASIDE), tape)
    }

    /** Behind C two edges bend across the ends of the strip. On the screen they are straight and nothing breaks. */
    @Test
    fun theSeamBehindAStand() {
        val corner = scene.stands.first { it.id == CORNER }
        shoot("place-round-seam", PlaceLook(corner.facing + BEHIND), PlaceMarks(), CORNER)
    }

    private fun shoot(
        name: String,
        look: PlaceLook?,
        marks: PlaceMarks,
        id: String = STAND,
    ) {
        val stand = place.stands.first { it.id == id }
        val views = checkNotNull(stand.pictures)
        val picture = if (look == null) views.still else checkNotNull(views.round)
        for (dark in listOf(false, true)) {
            val screen = ShotConfig.PhoneSmall.copy(dark = dark)
            Shot.capture(name, screen) {
                StudioTheme(dark = dark, reduceMotion = true) {
                    val pictures =
                        remember { PlacePictures(scene, look != null).apply { go(PlaceView.Inside(id), look) } }
                    val shot =
                        remember {
                            val image = StoreRoomPlace.image(picture.asset.value)
                            val round = RoundMath(scene.stands.first { it.id == id }, image.width, image.height)
                            StandShot(picture, image, round.takeIf { look != null })
                        }
                    val pen = rememberMarkPen()
                    RoundView(shot, pictures, {}, Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                        marks(marks, it, pen)
                    }
                }
            }
        }
    }

    private companion object {
        const val STAND = "b"
        const val CORNER = "c"
        const val FACING = 77.0
        const val ASIDE = 25.0
        const val BEHIND = 180.0
    }
}
