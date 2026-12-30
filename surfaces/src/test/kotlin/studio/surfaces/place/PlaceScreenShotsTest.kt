package studio.surfaces.place

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** What the renderer draws is not here: of the model only the page is seen that stands there until its first frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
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
            val seen = settled(screen, hand)
            assertTrue("$name has no picture", hand.sight != null || at.showing != Showing.ROOM)
            Shot.capture(name, screen) { Image(seen.asImageBitmap(), null) }
        }
    }

    /**
     * A shot looks once, and a page reads its picture only when it is there. So the page is played by our own clock until it
     * is at rest: the clock of the phone stands still when a test before this one has cleared the looper.
     */
    private fun settled(
        screen: ShotConfig,
        hand: TestHand,
    ): Bitmap {
        var seen: Bitmap? = null
        RuntimeEnvironment.setFontScale(screen.fontScale)
        try {
            PlaceDesk.open(hand, page = { Page(screen.dark, it, hand) }) { seen = pass() }
        } finally {
            RuntimeEnvironment.setFontScale(small.fontScale)
        }
        return checkNotNull(seen)
    }

    @Composable
    private fun Page(
        dark: Boolean,
        media: PlaceMedia,
        hand: TestHand,
    ) = StudioTheme(dark = dark, reduceMotion = true) { PlaceScreen(StoreRoomPlace.named, media, hand) {} }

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
