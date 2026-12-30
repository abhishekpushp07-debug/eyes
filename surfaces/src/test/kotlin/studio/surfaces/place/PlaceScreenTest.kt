package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.render.scene3d.api.PlaceView
import studio.script.model.scene.PlaceRef
import studio.surfaces.StoreRoomPlace
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.abs

@Suppress("MagicNumber") // Pixels, pinches and milliseconds of one finger.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class PlaceScreenTest {
    private val place = StoreRoomPlace.named
    private val label = place.stands.first { it.id == STAND }.label

    private fun state(
        tier: PlaceTier,
        showing: Showing = Showing.ROOM,
    ) = PlaceState(tier, Whereabouts(showing, STAND, "ground"))

    /** The model has its first frame, a picture is there as soon as it is read. */
    private fun PlaceDesk.seen(): String =
        if (hand.state.tier == PlaceTier.FULL) place.label.also { firstFrame() } else label

    @Test
    fun aTouchOnTheSameThingIsTheSameInEveryTierAndOnThePlan() {
        for (tier in PlaceTier.entries) {
            for (thing in listOf("crate", "lamp", "ladder")) {
                PlaceDesk.open(TestHand(place, state(tier))) {
                    touch(seen(), hand.picture(thing))
                    assertEquals("$tier $thing", state(tier).copy(thing = thing), hand.state)
                }
                PlaceDesk.open(TestHand(place, state(tier, Showing.PLAN))) {
                    touch(place.label, hand.plan(thing))
                    assertEquals("$tier plan $thing", state(tier, Showing.PLAN).copy(thing = thing), hand.state)
                    assertEquals(0, hand.misses)
                }
            }
        }
    }

    @Test
    fun aFailureInTheMiddleOfAReadingKeepsThePoint() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL), Ask.TAPE)) {
            touch(seen(), hand.picture("crate-a"))
            val held = state(PlaceTier.FULL).copy(tape = listOf("crate-a"))
            assertEquals(held, hand.state)
            model.fail("the driver is gone")
            pass()
            assertEquals(held.copy(tier = PlaceTier.ROUND), hand.state)
            assertTrue(model.closed)
            touch(label, hand.picture("crate-b"))
            assertEquals(100, hand.reading?.centimetres)
        }
    }

    @Test
    fun aFailureLeavesHimLookingWhereHeLooked() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            firstFrame()
            model.turn(90f, 0f)
            val heading = model.sight.value.look.heading
            assertTrue("$heading", abs(heading - place.stands.first { it.id == STAND }.facing) > 5)
            model.fail("the driver is gone")
            pass()
            assertEquals(PlaceTier.ROUND, hand.state.tier)
            assertEquals(heading, checkNotNull(hand.sight).look.heading, 0.001)
        }
    }

    @Test
    fun theModelShowsItsCrossesOnlyWhileTheTapeIsOut() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            firstFrame()
            for (tape in listOf(null, emptyList(), listOf("crate-a"), null)) {
                hand.change(hand.state.copy(tape = tape))
                pass()
                assertEquals("$tape", tape != null, model.tape)
            }
        }
    }

    /** What nobody sees costs the battery all the same. */
    @Test
    fun theModelRestsWhileTheDrawingLiesOverIt() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            fun draws(): Boolean {
                val before = model.frameCount
                model.firstFrame()
                return model.frameCount > before
            }
            firstFrame()
            val seen =
                listOf(label, "Plan", label).map { way ->
                    press(way)
                    draws()
                }
            assertEquals(listOf(true, false, true), seen)
        }
    }

    @Test
    fun aFingerOnThePictureDoesNotMeetTheDrawingThatIsStillFading() {
        for (tier in PlaceTier.entries - PlaceTier.FULL) {
            PlaceDesk.open(TestHand(place, state(tier, Showing.PLAN)), calm = false) {
                nodes().single { it.clickable && it.description == label }.activate()
                pass(48)
                touch(label, hand.picture("crate"))
                assertEquals("$tier", "crate" to 0, hand.state.thing to hand.misses)
            }
        }
    }

    @Test
    fun aRoundThatCannotBeReadGivesWayToTheStill() {
        val was = state(PlaceTier.ROUND).copy(tape = listOf("crate-a"))
        PlaceDesk.open(TestHand(place, was), lost = "storeroom-$STAND-round") {
            assertEquals(was.copy(tier = PlaceTier.STILL), hand.state)
            touch(label, hand.picture("crate-b"))
            assertEquals(100, hand.reading?.centimetres)
        }
    }

    @Test
    fun aModelThatShowsNothingForFourSecondsGivesWayAndThePlaceCouldBeTouchedAllTheTime() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            touch(label, hand.picture("crate"))
            assertEquals("crate", hand.state.thing)
            pass(2_000)
            assertEquals(PlaceTier.FULL, hand.state.tier)
            pass(1_500)
            assertEquals(state(PlaceTier.ROUND).copy(thing = "crate"), hand.state)
        }
    }

    @Test
    fun openingAPageAgainLeavesEveryStateAsItWas() {
        val session = PlaceSession(place)
        for (tier in PlaceTier.entries) {
            for (showing in Showing.entries.filter { tier == PlaceTier.FULL || it != Showing.MODEL }) {
                val was = state(tier, showing).copy(thing = "lamp", tape = listOf("crate-a"))
                val again = session.restore(session.save(was), PlaceMeans(model = true, rounds = true))
                assertEquals(was, again)
                PlaceDesk.open(TestHand(place, again)) {
                    if (tier == PlaceTier.FULL) firstFrame()
                    pass()
                    assertEquals(was, hand.state)
                }
            }
        }
    }

    @Test
    fun everyButtonLeadsSomewhereAndExactlyOneWayIsChosen() {
        val floors = place.floors.map { it.areas.single().label }
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            firstFrame()
            // A word that the title does not know reads as its key in brackets.
            assertEquals(emptyList<String>(), nodes().flatMap { listOf(it.label, it.description) }.filter { "<" in it })
            for (way in place.stands.map { it.label } + listOf("Model", "Plan", label)) {
                press(way)
                assertEquals(listOf(way), chosen() - floors.toSet())
            }
            press(floors.last())
            assertEquals(Whereabouts(Showing.MODEL, STAND, "loft"), hand.state.at)
            assertEquals("loft", model.level)
        }
        PlaceDesk.open(TestHand(place, state(PlaceTier.STILL))) {
            press(floors.last())
            assertEquals(Whereabouts(Showing.PLAN, STAND, "loft"), hand.state.at)
        }
    }

    @Test
    fun theDrawingIsNotCalledTheModelWhileTheModelIsNotReady() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL, Showing.MODEL))) {
            assertTrue("Plan" in chosen() && "Model" !in chosen())
            firstFrame()
            assertTrue("Model" in chosen() && "Plan" !in chosen())
        }
    }

    @Test
    fun thePlanTellsWhereHeCameFromOnThatFloorAndNotBeforeHeStoodThere() {
        fun PlaceDesk.came() = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }

        fun PlaceDesk.floors() =
            place.floors.map { floor ->
                press(floor.areas.single().label)
                came() to pass()
            }
        val outside = PlaceSession(place).open(PlaceMeans(model = true, rounds = true))
        PlaceDesk.open(TestHand(place, PlaceSession(place).show(outside, Showing.PLAN))) {
            val before = floors()
            firstFrame()
            press(label)
            press("Plan")
            val after = floors()
            assertEquals(listOf(emptyList(), emptyList<String>()), before.map { (said) -> said })
            assertEquals(listOf(listOf("You came from $label"), emptyList()), after.map { (said) -> said })
            val same = before.zip(after) { (_, was), (_, now) -> was.sameAs(now) }
            assertEquals("lit below, as before above", listOf(false, true), same)
        }
    }

    @Test
    fun nothingFlashesBesideAPictureInTheDark() {
        val ground = ColorTokens.Dark.surface0.toArgb()
        for (tier in PlaceTier.entries - PlaceTier.FULL) {
            PlaceDesk.open(TestHand(place, state(tier, Showing.PLAN)), calm = false) {
                nodes().single { it.clickable && it.description == label }.activate()
                val frames = List(20) { pass(16) }
                assertEquals("$tier", setOf(ground), frames.map { it.getPixel(180, 4) }.toSet())
                assertNotEquals("$tier", ground, frames.last().getPixel(180, 240))
            }
        }
    }

    @Test
    fun whatStandsBesideTheLevelsHasARowAndNothingLeavesNoGap() {
        val stands = place.stands.filter { it.eye.floor == "ground" }
        val low = PlaceRef(place.id, place.label, place.floors.take(1), stands, place.things)

        fun rows(more: @Composable (PlacePage) -> Unit): List<Rect> {
            val hand = TestHand(low, state(PlaceTier.STILL))
            var seen = emptyList<Rect>()
            PlaceDesk.open(hand, page = { PlaceScreen(low, it, hand, more = more) {} }) {
                seen = nodes().filter { it.clickable }.map { it.boundsInRoot }.distinctBy { it.top }
            }
            return seen
        }
        val alone = rows {}
        val beside = rows { page -> Pressable({ page.show(Showing.PLAN) }, description = "More") { Text("More") } }
        assertEquals(listOf(1, 2), listOf(alone.size, beside.size))
        assertEquals(alone.last().bottom, beside.last().bottom, 0.5f)
    }

    @Test
    fun aQuietPictureLeavesItsNamesToTheList() {
        for (quiet in listOf(false, true)) {
            val hand = TestHand(place, state(PlaceTier.STILL))
            PlaceDesk.open(hand, page = { PlaceScreen(place, it, hand, quiet) {} }) {
                val said = nodes().filter { !it.clickable }.map { it.description }.filter { it.isNotEmpty() }
                assertEquals(if (quiet) emptyList() else listOf(label), said)
                assertTrue(label in chosen())
            }
        }
    }

    @Test
    fun withoutAModelNoButtonPromisesOne() {
        val floors = place.floors.map { it.areas.single().label }
        for (tier in PlaceTier.entries - PlaceTier.FULL) {
            PlaceDesk.open(TestHand(place, state(tier))) {
                val ways = place.stands.map { it.label } + "Plan"
                assertEquals("$tier", ways + floors, nodes().filter { it.clickable }.map { it.description })
                for (way in ways) {
                    press(way)
                    assertEquals(listOf(way), chosen() - floors.toSet())
                }
            }
        }
    }

    @Test
    fun theOwnLetterLooksStraightAheadAgainAndAPinchIsAStepLikeAnyOther() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL))) {
            firstFrame()
            val ahead = model.sight.value.look.heading
            model.turn(90f, 0f)
            assertTrue(model.sight.value.look.heading !in ahead - 5..ahead + 5)
            press(label)
            assertEquals(ahead, model.sight.value.look.heading, 0.001)
            repeat(4) { model.zoom(1.3f) }
            pass()
            assertEquals(Showing.MODEL, hand.state.at.showing)
            repeat(20) { model.zoom(0.8f) }
            pass()
            assertEquals(Showing.ROOM, hand.state.at.showing)
            assertEquals(PlaceView.Inside(hand.state.at.stand), model.view.value)
        }
    }

    @Test
    fun theWallsRiseEveryTimeHeComesInButNotWhenThePhoneIsTurned() {
        fun opens(
            from: PlaceView,
            calm: Boolean = false,
            kept: SaveableStateRegistry = SaveableStateRegistry(null) { true },
        ) = PlaceDesk.open(TestHand(place, state(PlaceTier.FULL, Showing.MODEL)), calm, kept) {
            assertEquals(from, model.view.value)
            firstFrame()
            assertEquals(PlaceView.Outside, model.view.value)
        }
        val first = SaveableStateRegistry(null) { true }
        var turned = emptyMap<String, List<Any?>>()
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL, Showing.MODEL)), calm = false, kept = first) {
            assertEquals(PlaceView.Above("ground"), model.view.value)
            turned = first.performSave()
        }
        opens(PlaceView.Above("ground"))
        opens(PlaceView.Outside, kept = SaveableStateRegistry(turned) { true })
        opens(PlaceView.Outside, calm = true)
    }

    private companion object {
        const val STAND = "b"
    }
}
