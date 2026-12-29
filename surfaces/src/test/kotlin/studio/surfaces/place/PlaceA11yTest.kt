package studio.surfaces.place

import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.camera.PlacePictures
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Target
import studio.script.model.scene.around
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The place without a picture: everything here is read and pressed in the list, the ways and the bar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Degrees and shares of a picture.
internal class PlaceA11yTest {
    private val place = StoreRoomPlace.named
    private val words = Words.of("en")
    private val stands = place.stands.associateBy { it.id }
    private val names =
        (place.things.spots.map { it.id to it.label } + place.things.tape.map { it.id to it.label })
            .toMap()
    private val sides = listOf("Ahead", "Right", "Behind you", "Left")

    private fun open(
        ask: Ask? = null,
        stand: String = "a",
        means: PlaceMeans = PlaceMeans(model = false, rounds = false),
    ) = OpenPlace(place, ask, PlaceSession(place).open(means)).apply { touch(listOf(stand)) }

    private fun listed(
        open: OpenPlace,
        given: MutableList<Target>? = null,
        play: SpokenScreen.() -> Unit,
    ) {
        val deeds = PlaceDeeds({ null }, onAnswer = given?.let { list -> { list += it } })
        spokenScreen({
            StudioTheme(reduceMotion = true) { InWords { PlaceSheet(open, PlaceMedia(null) { null }, deeds) } }
        }) {
            pick("List")
            play()
        }
    }

    private val SemanticsNode.spoken: List<String>
        get() = listOf(label, description) + config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun String.names(name: String) = this == name || endsWith(": $name") || endsWith(", $name")

    private fun SpokenScreen.times(name: String) = nodes().sumOf { node -> node.spoken.count { it.names(name) } }

    private fun SpokenScreen.row(id: String) {
        val label = names.getValue(id)
        pick(nodes().single { it.clickable && it.label.names(label) }.label)
    }

    @Test
    fun everyNameIsReachedAndSpokenOnce() {
        val reached = mutableSetOf<String>()
        for (taping in listOf(false, true)) {
            val open = open().apply { measure(taping) }
            listed(open) {
                val told = { open.place.told(open.state, words).mapTo(mutableSetOf()) { it.id } }
                for (stand in stands.keys) {
                    open.touch(listOf(stand))
                    reached += told()
                    for ((id, name) in names) assertEquals(if (id in told()) 1 else 0, times(name), "$name from $stand")
                }
                pick("Plan")
                pick("Loft")
                reached += told()
                for ((id, name) in names) assertEquals(if (id in told()) 1 else 0, times(name), "$name from outside")
            }
        }
        assertEquals(names.keys, reached)
    }

    @Test
    fun inTheRoomItNamesOnlyWhatAPictureOfTheStandShows() {
        for ((id, stand) in stands) {
            val open = open(stand = id)
            val things = place.told(open.state, words).map { it.id }
            open.measure(true)
            val points = place.told(open.state, words).map { it.id }
            assertEquals(place.around(stand).map { it.id }.toSet(), (things + points).toSet())
            assertEquals(
                place.things.spots
                    .map { it.id }
                    .filter { it in things }
                    .toSet(),
                things.toSet(),
            )
        }
    }

    /** The baked strip knows nothing of the rule: its middle is where he looks, and its width is a whole turn. */
    @Test
    fun theDirectionsAreThoseOfTheBakedPictures() {
        val seen = mutableSetOf<String>()
        for ((id, stand) in stands) {
            val open = open(stand = id)
            val told = place.told(open.state, words) + place.told(open.apply { measure(true) }.state, words)
            for (region in checkNotNull(checkNotNull(stand.pictures).round).regions.filter { it.id in names }) {
                val turned = (region.middle() - 0.5) * 360 + 45
                val side = sides[(turned.mod(360.0) / 90).toInt()]
                val said = told.single { it.id == region.id }.words
                // Close to a border the middle of a thing may lie on the other side of it than its point.
                if (turned.mod(90.0) !in 8.0..82.0 || sides.none(said::startsWith)) continue
                assertTrue(said.startsWith(side), "'$said' from $id, and the picture says $side")
                seen += "$id $side"
            }
        }
        assertEquals(sides.toSet(), seen.mapTo(mutableSetOf()) { it.substringAfter(' ') })
        assertEquals(stands.keys, seen.mapTo(mutableSetOf()) { it.substringBefore(' ') })
    }

    private fun ImageRegion.middle(): Double {
        val across = if (shape == "poly") coords.filterIndexed { index, _ -> index % 2 == 0 } else null
        return across?.let { (it.min() + it.max()) / 2 }
            ?: if (shape == "rect") coords[0] + coords[2] / 2 else coords[0]
    }

    @Test
    fun theThreeQuestionsAreAnsweredWithoutAPicture() {
        val answers = mutableListOf<Target>()
        val confirm = words.text(LexKeys.DECISION_CONFIRM)
        listed(open(Ask.TOUCH), answers) {
            row("crate")
            pick(confirm)
        }
        listed(open(Ask.STAND), answers) {
            pick("C")
            assertTrue(nodes().any { it.label == "You are here: C, under the window" })
            pick(confirm)
        }
        listed(open(Ask.TAPE, "d"), answers) {
            row("hatch-b")
            row("hatch-c")
            assertTrue(nodes().any { it.label == "70 cm, Hatch, second corner to Hatch, third corner" })
            pick(confirm)
        }
        val wanted =
            listOf(
                Ask.TOUCH to listOf("crate"),
                Ask.STAND to listOf("c"),
                Ask.TAPE to listOf("hatch-b", "hatch-c"),
            )
        assertEquals(wanted.map { (ask, on) -> Places.answer(place, ask, on) }, answers.toList<Target?>())
    }

    @Test
    fun aRowDoesWhatAFingerDoesOnTheThingItself() {
        var both = 0
        for (taping in listOf(false, true)) {
            for (stand in stands.keys) {
                val finger = open(stand = stand).apply { measure(taping) }
                val hand = open(stand = stand).apply { measure(taping) }
                listed(hand) {
                    for (id in place.told(hand.state, words).map { it.id }) {
                        val under = under(stand, id) ?: continue
                        finger.touch(under)
                        row(id)
                        assertEquals(finger.state, hand.state, "$id from $stand, taping: $taping")
                        both++
                    }
                }
            }
        }
        assertTrue(both >= place.things.spots.size + place.things.tape.size, "only $both were compared")
    }

    /** What a finger finds in the still exactly there. Null when it cannot be seen there or something stands before it. */
    private fun under(
        stand: String,
        id: String,
    ): List<String>? {
        val scene = StoreRoomPlace.scene
        val pictures = PlacePictures(scene, false).apply { picture(300, 400) }
        pictures.go(PlaceView.Inside(stand))
        val sight = pictures.sight.value
        val at = sight.project(scene.holds.first { it.id == id }.at)?.takeIf { it.x in 0.0..1.0 && it.y in 0.0..1.0 }
        val still = checkNotNull(checkNotNull(stands.getValue(stand).pictures).still)
        val names = at?.let { StandShot(still, ImageBitmap(1, 1)).names(scene, sight, it, 0.02) }
        val kind = if (place.things.spots.any { it.id == id }) place.things.spots.map { it.id } else names.orEmpty()
        return names?.takeIf { found -> found.firstOrNull { it in kind } == id }
    }

    @Test
    fun whoeverListensFindsTheListOpenAndEverybodyElseThePicture() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        for (listens in listOf(true, false)) {
            shadowOf(manager).setTouchExplorationEnabled(listens)
            val open = open()
            spokenScreen({
                InWords { PlaceSheet(open, PlaceMedia(null) { null }, PlaceDeeds({ null })) }
            }) {
                assertEquals(listens, nodes().any { "You are here" in it.label })
            }
        }
    }

    @Test
    fun theHeadIsTurnedWithoutAFingerOnlyWhereItTurns() {
        val open = OpenPlace(place, null, PlaceSession(place).open(PlaceMeans(model = true, rounds = true)))
        val hand = TestHand(place, open.state)
        PlaceDesk.open(hand, page = { PlaceSheet(open, it, PlaceDeeds({ null })) }) {
            fun turns() = nodes().count { it.clickable && it.description in listOf("Turn left", "Turn right") }
            firstFrame()
            press("C, under the window")
            assertEquals(2, turns())
            val straight = model.sight.value.look.heading
            press("Turn right")
            assertEquals(45.0, (model.sight.value.look.heading - straight).mod(360.0), 0.01)
            press("Turn left")
            assertEquals(0.0, (model.sight.value.look.heading - straight + 1).mod(360.0) - 1, 0.01)
            press("List")
            assertEquals(0, turns(), "there is no picture to turn")
            press("List")
            press("Plan")
            assertEquals(0, turns(), "a drawing lies still")
        }
        listed(open()) {
            pick("List")
            assertFalse(nodes().any { it.description == "Turn left" }, "a still lies still")
        }
    }

    @Test
    fun itSpeaksInTheLanguageOfTheGame() {
        val state = open(stand = "c").state
        val said =
            listOf("en", "hi-Latn", "hi").map {
                place
                    .told(state, Words.of(it))
                    .first { row ->
                        row.id == "square"
                    }.words
            }
        val name = "1, Clean square in the dust"
        assertEquals(listOf("Ahead, low: $name", "Saamne, neeche: $name", "सामने, नीचे: $name"), said)
    }
}
