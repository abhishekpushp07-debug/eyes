package studio.surfaces.place

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.Places.Slip
import studio.engine.place.evidence
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The whole page with what lies on the picture and what stands under it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceSheetShotsTest {
    private val place = StoreRoomPlace.named
    private val small = ShotConfig.PhoneSmall
    private val screens = listOf(small, small.copy(dark = true), small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
    private val media = PlaceMedia(null) { null }
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))

    /** The page with its picture there from the first frame, because a shot does not wait for one to be read. */
    @Composable
    private fun Page(
        open: OpenPlace,
        deeds: PlaceDeeds,
        onWritten: (() -> Unit)?,
    ) {
        val hand = rememberPlaceHand(open)
        val stand = open.state.at.stand
        val still = checkNotNull(place.stands.first { it.id == stand }.pictures).still
        val pictures = remember { PlacePictures(StoreRoomPlace.scene, false).apply { go(PlaceView.Inside(stand)) } }
        Stacked(
            picture = {
                Box {
                    val shot = remember { StandShot(still, StoreRoomPlace.image(still.asset.value)) }
                    RoundView(shot, pictures, {}, Modifier.matchParentSize(), hand.near) { with(hand) { over(it) } }
                    PlaceOver(open, deeds)
                }
            },
            rows = {
                Column(scrolls()) {
                    PlaceWays(remember { PlacePage(place, media, hand, enters = false) })
                    PlaceBar(open, deeds)
                }
            },
            foot = { PlaceFoot(open, deeds, onWritten) },
        )
    }

    private fun shoot(
        name: String,
        ask: Ask,
        vararg touched: String,
        earned: Boolean = false,
    ) {
        for (screen in screens) {
            val open = OpenPlace(place, ask, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
            touched.forEach { open.touch(listOf(it)) }
            if (ask == Ask.TAPE) open.shelf = TapeShelf().keep(crate).carry(crate)
            val slip = Slip(null, "Nailed shut. The nails are new, and the lid has never been lifted since.")
            val deeds =
                PlaceDeeds(
                    { id -> slip.takeIf { id == "crate" } },
                    "Where did it stand?",
                    onBack = if (earned) ({}) else null,
                ) {}
            Shot.capture(name, screen) {
                InWords {
                    StudioTheme(
                        dark = screen.dark,
                        reduceMotion = true,
                    ) { Page(open, deeds, if (earned) ({}) else null) }
                }
            }
        }
    }

    @Test
    fun aSlipLiesOnThePicture() = shoot("place-sheet-slip", Ask.TOUCH, "c", "crate")

    @Test
    fun theTapeLiesInTheBar() = shoot("place-sheet-tape", Ask.TAPE, "d", "hatch-b", "hatch-c")

    /** After three wrong lengths: the way out, the written answers and what he chose himself. */
    @Test
    fun theWrittenAnswersWaitBesideTheAnswer() = shoot("place-sheet-offer", Ask.TOUCH, "c", "crate", earned = true)
}
