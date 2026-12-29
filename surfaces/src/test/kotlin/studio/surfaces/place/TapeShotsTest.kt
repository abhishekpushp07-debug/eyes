package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.evidence
import studio.kernel.PinId
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.script.model.Words
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plan.PlanDrawing
import studio.ui.phone.plan.PlanPins
import studio.ui.phone.plan.pins
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The crate over the hatch and the hatch over the crate, in the picture and on the plan. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The picture takes what the bar leaves.
internal class TapeShotsTest {
    private val place = StoreRoomPlace.place
    private val scene = StoreRoomPlace.scene
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
    private val hatch = checkNotNull(Places.evidence(place, "hatch-b", "hatch-c"))
    private val shelf = TapeShelf(listOf(crate, hatch))

    @Test
    fun theCrateHangsOverTheHatch() = shoot("long", "d", listOf("hatch-b", "hatch-c"), crate)

    @Test
    fun theHatchLeavesAGapOnTheCrate() = shoot("short", "b", listOf("crate-a", "crate-b"), hatch)

    private fun shoot(
        name: String,
        stand: String,
        names: List<String>,
        carried: PinId,
    ) {
        val tape = place.tape(names, carried)
        for (dark in listOf(false, true)) {
            val screen = ShotConfig.PhoneSmall.copy(dark = dark)
            Shot.capture("place-laid-$name", screen) { Page(dark, tape, carried) { Picture(stand, tape, it) } }
            Shot.capture("place-laid-plan-$name", screen) { Page(dark, tape, carried) { Plan(stand, tape, it) } }
        }
    }

    @Composable
    private fun Page(
        dark: Boolean,
        tape: Tape,
        carried: PinId,
        view: @Composable (Modifier) -> Unit,
    ) = StudioTheme(dark = dark, reduceMotion = true) {
        val words = remember { Words.of("hi-Latn") }
        CompositionLocalProvider(LocalStudioLexicon provides words) {
            Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                view(Modifier.weight(1f).fillMaxWidth())
                TapeBar(tape, place.kept(shelf, words), shelf.copy(carried = carried), {})
            }
        }
    }

    @Composable
    private fun Picture(
        id: String,
        tape: Tape,
        modifier: Modifier,
    ) {
        val stand = place.stands.first { it.id == id }
        val still = checkNotNull(stand.pictures).still
        val pictures = remember { PlacePictures(scene, false).apply { go(PlaceView.Inside(id)) } }
        val shot = remember { StandShot(still, StoreRoomPlace.image(still.asset.value)) }
        val pen = rememberMarkPen()
        val marks = PlaceMarks(null, tape.ends.map { place.point(it.at) }, tape.number(Studio.lexicon))
        RoundView(shot, pictures, {}, modifier) {
            marks(marks, it, pen)
            laid(place, tape, it, pen)
        }
    }

    @Composable
    private fun Plan(
        id: String,
        tape: Tape,
        modifier: Modifier,
    ) {
        val level =
            place.stands
                .first { it.id == id }
                .eye.floor
        val floor = place.floors.first { it.id == level }
        val pen = rememberMarkPen()
        val number = tape.number(Studio.lexicon)
        PlanDrawing(floor, modifier, PlanPins(remember { place.pins(level) })) { tape(tape, it, number, pen) }
    }
}
