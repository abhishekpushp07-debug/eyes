package studio.surfaces.place

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlacePictures
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description
import studio.ui.kit.a11y.say
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The crate is 100 cm wide and the hatch 60. That it never came through is all there is to see here, so he must see it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Pixels of a small phone and shares of a picture.
internal class CloserTest {
    private val place = StoreRoomPlace.place
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
    private val red = ColorTokens.Dark.danger.toArgb()

    /** He stands on [stand] and has the width of the hatch on his tape. The picture is as small as with the largest letters. */
    private fun page(
        stand: String,
        round: Boolean = false,
        calm: Boolean = true,
        play: PlaceDesk.(OpenPlace, PlacePictures) -> Unit,
    ) {
        val means = PlaceMeans(model = false, rounds = round)
        val open = OpenPlace(place, Ask.TAPE, PlaceSession(place).open(means))
        (listOf(stand) + ENDS).forEach { open.touch(listOf(it)) }
        val shots = checkNotNull(place.stands.first { it.id == stand }.pictures)
        val shot = if (round) checkNotNull(shots.round) else shots.still
        val image = StoreRoomPlace.image(shot.asset.value)
        val math = RoundMath(StoreRoomPlace.scene.stands.first { it.id == stand }, image.width, image.height)
        val pictures = PlacePictures(StoreRoomPlace.scene, round).apply { go(PlaceView.Inside(stand)) }
        val seen = StandShot(shot, image, math.takeIf { round })
        PlaceDesk.open(
            TestHand(place, open.state),
            calm = calm,
            page = {
                val hand = rememberPlaceHand(open)
                Box(Modifier.fillMaxSize(), Alignment.TopStart) {
                    RoundView(seen, pictures, hand::touch, Modifier.size(135.dp, 180.dp).say(PICTURE), hand.near) {
                        with(hand) { over(it) }
                    }
                }
            },
        ) { play(open, pictures) }
    }

    private fun OpenPlace.lay() {
        shelf = shelf.keep(crate).carry(crate)
    }

    /** From one end to the other of everything that has the colour of what does not fit. */
    private fun Bitmap.over(): Double {
        val red = (0 until width * height).filter { getPixel(it % width, it / width) == red }
        if (red.isEmpty()) return 0.0
        val (across, down) = red.map { it % width } to red.map { it / width }
        return hypot(across.max() - across.min() + 1.0, down.max() - down.min() + 1.0)
    }

    @Test
    fun whatDoesNotFitIsAsLongAsAFingerIsWideInTheSmallestPicture() {
        val seen =
            listOf("b", "d").flatMap { stand ->
                listOf(false, true).map { round ->
                    var over = 0.0
                    page(stand, round) { open, _ ->
                        assertEquals(0.0, pass().over(), "nothing is laid yet")
                        open.lay()
                        over = pass().over()
                    }
                    "$stand round $round" to over
                }
            }
        assertEquals(emptyList(), seen.filter { (_, over) -> over < 24 }, "$seen")
    }

    /** The whole page and not the picture alone: what he sees when he lays the old length on the hatch. */
    @Test
    fun onThePageOfTheRoomHeComesCloserToo() {
        val open = OpenPlace(place, Ask.TAPE, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
        (listOf("d") + ENDS).forEach { open.touch(listOf(it)) }
        PlaceDesk.open(
            TestHand(place, open.state),
            page = { media -> PlaceScreen(place, media, rememberPlaceHand(open)) {} },
        ) {
            assertEquals(0.0, pass().over(), "nothing is laid yet")
            open.lay()
            val near = pass().over()
            val stand = place.stands.first { it.id == "d" }.label
            val size = nodes().last { !it.clickable && it.description == stand }.boundsInRoot
            // The ceiling: nothing is there to be touched, so he steps back.
            touch(stand, Offset(CORNER - size.width / 2, CORNER - size.height / 2))
            val far = pass().over()
            assertEquals(0 to ENDS, open.misses to open.state.tape, "he only stepped back")
            assertTrue(far > 0 && near > far * 1.2, "$near, then $far")
        }
    }

    @Test
    fun heComesCloserInOneMovementAndAtOnceWhenThePhoneIsCalm() {
        for (calm in listOf(false, true)) {
            page("b", calm = calm) { open, _ ->
                open.lay()
                pass(16)
                val way = List(60) { pass(16).over() }
                val last = way.last()
                assertTrue(way.zipWithNext().all { (a, b) -> b >= a - 2 }, "he sways: $way")
                assertEquals(calm, way.first() == last, "calm: $calm, $way")
                assertTrue(way[45] == last, "it takes too long: $way")
            }
        }
    }

    @Test
    fun aFingerFromCloseByMeansWhatLiesUnderIt() {
        page("d") { open, pictures ->
            open.lay()
            pass()
            val near = pictures.sight.value.part(open.near())
            assertTrue(near.share < 0.8f, "$near")
            // The third corner of the hatch lies beside the tape. Without the closer look the same finger hits nothing.
            val corner =
                checkNotNull(
                    pictures.sight.value.project(
                        place.point(
                            place.things.tape
                                .first {
                                    it.id ==
                                        "hatch-c"
                                }.at,
                        ),
                    ),
                )
            val finger =
                Offset(((corner.x - near.left) / near.share).toFloat(), ((corner.y - near.top) / near.share).toFloat())
            assertTrue(finger.x in 0f..1f && finger.y in 0f..1f, "$finger is out of the picture")
            touch(PICTURE, Offset((finger.x - 0.5f) * 135, (finger.y - 0.5f) * 180))
            assertEquals("hatch-c", open.state.tape?.last())
        }
    }

    @Test
    fun aFingerOnNothingIsAStepBackAndTheNextOneIsAMiss() {
        page("d") { open, _ ->
            open.lay()
            val near = pass().over()
            touch(PICTURE, FLOOR)
            assertEquals(0 to ENDS, open.misses to open.state.tape, "he only stepped back")
            val far = pass().over()
            assertTrue(far > 0 && far < near * 0.8, "$near, then $far")
            touch(PICTURE, FLOOR)
            assertEquals(1, open.misses)
        }
    }

    @Test
    fun heStepsBackWhenHeTurnsHisHeadAndWhenHePutsTheLengthDown() {
        val ahead =
            StoreRoomPlace.scene.stands
                .first { it.id == "d" }
                .facing
        page("d", round = true) { open, pictures ->
            open.lay()
            val near = pass().over()
            pictures.go(PlaceView.Inside("d"), PlaceLook(ahead + 5))
            val turned = pass().over()
            assertTrue(turned > 0 && turned < near * 0.8, "$near, then $turned")
            open.shelf = open.shelf.carry(crate)
            assertEquals(0.0, pass().over())
            open.lay()
            assertTrue(pass().over() > turned * 1.2, "it is laid once more, and he bends down once more")
        }
    }

    /** The marks lie on the things from everywhere: one part of the picture has the same eyes for all that is drawn. */
    @Test
    fun thePartOfThePictureHasTheEyesOfTheWhole() {
        val stand = StoreRoomPlace.scene.stands.first { it.id == "d" }
        val part = Part(0.3f, 0.5f, 0.4f)
        for (point in StoreRoomPlace.scene.holds.map { it.at }) {
            val whole = stand.still.project(point) ?: continue
            val seen = checkNotNull(part.of(stand.still).project(point))
            val back = part.whole(seen)
            assertEquals(whole.x, back.x, 1e-6)
            assertEquals(whole.y, back.y, 1e-6)
            val way = part.of(stand.still).through(seen)
            val again = checkNotNull(stand.still.project(stand.eye + way))
            assertEquals(whole.x, again.x, 1e-6)
            assertEquals(whole.y, again.y, 1e-6)
        }
        assertEquals(PicturePoint(0.5, 0.5), Part().whole(PicturePoint(0.5, 0.5)))
    }

    @Test
    fun aTapeThatLeavesThePictureBringsHimNowhere() {
        val sight =
            StoreRoomPlace.scene.stands
                .first { it.id == "a" }
                .still
        val ends =
            ENDS.map { name ->
                place.point(
                    place.things.tape
                        .first { it.id == name }
                        .at,
                )
            }
        assertEquals(Part(), sight.part(ends))
        assertEquals(Part(), sight.part(emptyList()))
        val behind = sight.eye - sight.look.ahead
        val before = sight.eye + sight.look.ahead
        assertEquals(Part(), sight.part(listOf(before, before, behind)))
        // The old length may go on beyond the edge. What there is of it is seen.
        val right = sight.look.right
        val part = sight.part(listOf(before + right * 0.3, before + right * 0.4, before + right * 5.0))
        assertTrue(part.share < 1f && part.left + part.share in 0.999f..1.001f, "$part")
    }

    private fun OpenPlace.near(): List<ScenePoint> {
        val (first, second) = tape.ends.map { place.point(it.at) }
        return listOf(first, second, checkNotNull(tape.laid).end(first, second))
    }

    private companion object {
        const val PICTURE = "picture"
        const val CORNER = 40f

        /** Nothing lies there. The outer 24 dp on either side of a picture are left to the phone's own Back. */
        val FLOOR = Offset(-40f, 84f)
        val ENDS = listOf("hatch-a", "hatch-b")
    }
}
