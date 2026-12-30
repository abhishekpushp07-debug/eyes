package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.Words
import studio.script.model.scene.PlaceRef
import studio.script.model.words.P68Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plan.PlanDrawing
import studio.ui.phone.plan.PlanPins
import studio.ui.phone.plan.pins
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The same room under another name. */
internal fun PlaceRef.copyAs(name: String) = PlaceRef(AssetId(name), label, floors, stands, things)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Pixels of a phone and centimetres of the store room.
internal class TapeTest {
    private val place = StoreRoomPlace.place
    private val scene = StoreRoomPlace.scene
    private val session = PlaceSession(place)
    private val names = listOf("crate-a", "crate-b")
    private val words = Words.of("en")

    private fun name(
        first: String,
        second: String,
    ) = checkNotNull(Places.evidence(place, first, second))

    private fun PlaceSight.on(name: String): PicturePoint =
        checkNotNull(project(scene.holds.first { it.id == name }.at))

    /** The names under a finger on each end, one after the other. */
    private fun reads(
        means: PlaceMeans,
        under: List<List<String>>,
    ): Tape {
        val open = session.go(session.open(means), STAND)
        val state = under.fold(open) { state, found -> checkNotNull(session.touch(state, found, Ask.TAPE)) }
        return place.tape(state.tape.orEmpty())
    }

    private fun picture(turns: Boolean): List<List<String>> {
        val pictures = PlacePictures(scene, turns)
        pictures.picture(WIDTH, HEIGHT)
        pictures.go(PlaceView.Inside(STAND))
        val stand = checkNotNull(place.stands.first { it.id == STAND }.pictures)
        val round = RoundMath(scene.stands.first { it.id == STAND }, 2880, 800).takeIf { turns }
        val shot = StandShot(if (turns) checkNotNull(stand.round) else stand.still, ImageBitmap(1, 1), round)
        val sight = pictures.sight.value
        return names.map { shot.names(scene, sight, sight.on(it), REACH) }
    }

    private suspend fun model(): List<List<String>> {
        val viewer = FakeScene3d().openPlace(scene)
        viewer.attach(WIDTH, HEIGHT)
        viewer.firstFrame()
        viewer.go(PlaceView.Inside(STAND))
        val sight = viewer.sight.value
        return names.map {
            val at = sight.on(it)
            viewer.pick((at.x * WIDTH).toFloat(), (at.y * HEIGHT).toFloat())
        }
    }

    private fun plan(): List<List<String>> {
        val under = mutableListOf<List<String>>()
        val floor = place.floors.first()
        spokenScreen({ PlanDrawing(floor, pins = PlanPins(place.pins(floor.id)), onTouch = { under += it.names }) }) {
            names.forEach(::custom)
        }
        return under
    }

    @Test
    fun theSameReadingInThreeTiersAndOnThePlan() =
        runTest {
            val expected = place.tape(names)
            assertEquals(100, expected.reading?.centimetres)
            assertEquals("tape:storeroom:crate-a:crate-b", expected.evidence?.value)
            assertEquals(expected, reads(PlaceMeans(model = true, rounds = true), model()))
            assertEquals(expected, reads(PlaceMeans(model = false, rounds = true), picture(turns = true)))
            assertEquals(expected, reads(PlaceMeans(model = false, rounds = false), picture(turns = false)))
            assertEquals(expected, reads(PlaceMeans(model = false, rounds = false), plan()))
        }

    @Test
    fun oneEndIsHeldTwoAreReadAndAThirdStartsAgain() {
        val said =
            listOf(emptyList(), names.take(1), names).map { place.tape(it).said(words) }
        assertEquals(listOf("Touch two crosses", "From crate-a to where?", "100 cm, crate-a to crate-b"), said)
        val again = reads(PlaceMeans(model = false, rounds = false), (names + "hatch-a").map(::listOf))
        assertEquals(listOf("hatch-a") to null, again.ends.map { it.id } to again.reading)
    }

    @Test
    fun keepingListingCarryingAndRemoving() {
        val crate = name("crate-b", "crate-a")
        val hatch = name("hatch-a", "hatch-b")
        val both = TapeShelf().keep(crate).keep(hatch).keep(crate)
        assertEquals(
            listOf("100 cm, crate-a to crate-b", "60 cm, hatch-a to hatch-b"),
            place.kept(both, words).map { it.text },
        )
        assertEquals(crate, both.carry(crate).carried)
        assertNull(both.carry(crate).carry(crate).carried)
        assertNull(TapeShelf().carry(crate).carried, "only what is kept can be carried")
        assertEquals(TapeShelf(listOf(hatch)), both.carry(crate).drop(crate))
        assertEquals(hatch, both.carry(hatch).drop(crate).carried)
        assertEquals(emptyList(), place.copyAs("yard").kept(both, words), "another room has other readings")
    }

    @Test
    fun aKeptReadingCostsUnderSixtyBytes() {
        val points = place.things.tape.map { it.id }
        for (first in points) {
            for (second in points - first) assertTrue(name(first, second).value.encodeToByteArray().size < 60)
        }
    }

    private var shelf by mutableStateOf(TapeShelf())
    private var touched by mutableStateOf(names)

    private fun bar(
        words: Lexicon = this.words,
        play: SpokenScreen.() -> Unit,
    ) {
        shelf = TapeShelf()
        touched = names
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides words) {
                TapeBar(place.tape(touched, shelf.carried), place.kept(shelf, words), shelf, { shelf = it })
            }
        }, play)
    }

    @Test
    fun theBarKeepsLaysAndRemovesByButtonsAlone() =
        bar {
            pick("Keep")
            assertTrue(nodes().none { it.label == "Keep" }, "it is kept already")
            touched = listOf("hatch-a", "hatch-b")
            pick("Lay it here")
            assertNotNull(nodes().find { "40 cm too long" in it.label })
            pick("Take it off")
            assertFalse(nodes().any { "too long" in it.label })
            pick("Remove")
            assertEquals(TapeShelf(), shelf)
        }

    /** The words on the glass stay as they are. Only his reader says more, in the line that it reads out by itself. */
    @Test
    fun aReaderHearsThatItIsKeptAndHearsItInTheListInThreeLanguages() {
        val said =
            listOf(
                Triple("hi-Latn", "Rakh liya", "Jagah nahi bachi. Rakhi hui koi cheez hatao"),
                Triple("hi", "रख लिया", "जगह नहीं बची। रखी हुई कोई चीज़ हटाओ"),
                Triple("en", "Kept", "No place left. Remove something you kept"),
            )
        for ((tag, kept, full) in said) {
            val words = Words.of(tag)
            val crate = place.tape(names).said(words)
            bar(words) {
                fun line() = nodes().single { SemanticsProperties.LiveRegion in it.config }
                val before = line().id
                assertTrue(crate in readAloud())
                pick(words.text(P68Words.KEEP))
                assertTrue("$crate. $kept" in readAloud(), tag)
                assertEquals(before to crate, line().run { id to label }, "the same line, or nothing is read out")
                touched = listOf("hatch-a", "hatch-b")
                assertTrue(crate in readAloud(), "$tag, in the list")
                assertFalse(readAloud().any { kept in it }, "the hatch is not kept")
                shelf = shelf.copy(full = true)
                assertTrue(full in readAloud() && nodes().none { it.label == words.text(P68Words.KEEP) }, tag)
            }
        }
    }

    @Test
    fun aTouchThatFindsNothingSaysOneWordEachTime() {
        var misses by mutableIntStateOf(0)
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides words) { NothingThere(misses) }
        }) {
            fun shown() = nodes().any { it.label == "Nothing" }
            assertFalse(shown())
            repeat(2) {
                misses++
                assertTrue(shown())
                advance(1_600)
                assertFalse(shown())
            }
        }
    }

    private companion object {
        const val STAND = "b"
        const val WIDTH = 1080
        const val HEIGHT = 1440
        const val REACH = 0.05
    }
}
