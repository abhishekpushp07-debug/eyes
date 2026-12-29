package studio.surfaces.place

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.render.scene3d.fake.FakeScene3d
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** What the renderer draws is not here: of the model only the page is seen that stands there until its first frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceScreenShotsTest {
    private val small = ShotConfig.PhoneSmall
    private val screens = listOf(small, small.copy(dark = true), small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))

    private fun shoot(
        name: String,
        tier: PlaceTier,
        at: Whereabouts,
    ) {
        for (screen in screens) {
            val hand = TestHand(StoreRoomPlace.named, PlaceState(tier, at, thing = "crate"))
            val media = PlaceMedia(FakeScene3d()) { StoreRoomPlace.image(it.value) }
            Shot.capture(name, screen) {
                InWords {
                    StudioTheme(dark = screen.dark, reduceMotion = true) {
                        Settled { PlaceScreen(StoreRoomPlace.named, media, hand) {} }
                    }
                }
            }
            assertTrue("$name has no picture", hand.sight != null || at.showing != Showing.ROOM)
        }
    }

    @Test
    fun theDrawingUntilTheModelIsReady() {
        shoot("place-page-waiting", PlaceTier.FULL, Whereabouts(Showing.MODEL, "b", "ground"))
    }

    @Test
    fun aRound() {
        shoot("place-page-round", PlaceTier.ROUND, Whereabouts(Showing.ROOM, "a", "ground"))
    }

    @Test
    fun aStill() {
        shoot("place-page-still", PlaceTier.STILL, Whereabouts(Showing.ROOM, "c", "ground"))
    }

    @Test
    fun theDrawingOfTheUpperFloor() {
        shoot("place-page-plan", PlaceTier.STILL, Whereabouts(Showing.PLAN, "d", "loft"))
    }
}
