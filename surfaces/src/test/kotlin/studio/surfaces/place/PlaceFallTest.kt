package studio.surfaces.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.surfaces.StoreRoomPlace
import kotlin.math.abs

/** What fails under his hand leaves him where he is, with what he holds. */
@Suppress("MagicNumber") // Pixels, degrees and milliseconds of one finger.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class PlaceFallTest {
    private val place = StoreRoomPlace.named
    private val label = place.stands.first { it.id == STAND }.label

    private fun state(tier: PlaceTier) = PlaceState(tier, Whereabouts(Showing.ROOM, STAND, "ground"))

    @Test
    fun aFailureInTheMiddleOfAReadingKeepsThePoint() {
        PlaceDesk.open(TestHand(place, state(PlaceTier.FULL), Ask.TAPE)) {
            firstFrame()
            touch(place.label, hand.picture("crate-a"))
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

    private companion object {
        const val STAND = "b"
    }
}
