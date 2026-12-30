package studio.surfaces.place

import androidx.compose.runtime.remember
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description
import kotlin.math.abs

/** A picture of a room is right only for one pair of eyes. */
@Suppress("MagicNumber") // Pixels, degrees and milliseconds of one finger.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class PlaceEyeTest {
    private val place = StoreRoomPlace.named
    private val eyes = StoreRoomPlace.scene.stands.associate { it.id to it.eye }
    private val names = place.stands.associate { it.id to it.label }

    private fun hand() = TestHand(place, PlaceState(PlaceTier.ROUND, Whereabouts(Showing.ROOM, "a", "ground")))

    @Test
    fun heLooksThroughTheEyesOfThePictureThatIsThereAndNotOfTheNextOne() {
        val read = CompletableDeferred<Unit>()
        val hand = hand()

        fun PlaceDesk.sees(stand: String) {
            val said = nodes().filter { !it.clickable && it.description in names.values }.map { it.description }
            assertEquals(names.getValue(stand) to eyes[stand], said.single() to checkNotNull(hand.sight).eye)
        }
        PlaceDesk.open(hand, page = { media ->
            val slow =
                remember(media) {
                    PlaceMedia(media.scene) { id ->
                        if ("-b" in id.value) read.await()
                        media.picture(id)
                    }
                }
            PlaceScreen(place, slow, hand) {}
        }) {
            sees("a")
            press(names.getValue("b"))
            assertEquals("b", hand.state.at.stand)
            sees("a")
            read.complete(Unit)
            pass()
            sees("b")
        }
    }

    @Test
    fun aFlickOverARoundGlidesOnAndRestsAndStaysWithTheFingerWhenHeWantsItCalm() {
        for (calm in listOf(false, true)) {
            PlaceDesk.open(hand(), calm) {
                val on = names.getValue("a")

                fun heading() = checkNotNull(hand.sight).look.heading
                val before = heading()
                flick(on, -20f)
                pass(1)
                val left = heading()
                assertTrue("$before to $left", abs(left - before) > 5)
                val rest = List(2) { pass().let { heading() } }
                assertEquals(rest.first(), rest.last(), 0.0)
                assertEquals("calm: $calm, $left to $rest", !calm, abs(rest.last() - left) > 1)
            }
        }
    }
}
