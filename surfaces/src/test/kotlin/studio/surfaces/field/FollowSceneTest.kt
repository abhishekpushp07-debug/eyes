package studio.surfaces.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.scene.FloorPlan
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Points on the screen.
internal class FollowSceneTest {
    private val words = Words.of("en")
    private val steps = listOf(P65Words.GO, P65Words.WHICH, P65Words.HOW).map(words::text)

    @Test
    fun aWayAndADistanceMakeOneMove() =
        play(StreetSample.walk()) { walk ->
            go()
            assertTrue(
                walk.view.order.moves
                    .isEmpty(),
            )
            pick("Past the lamp maker")
            go()
            assertTrue(
                walk.view.order.moves
                    .isEmpty(),
            )
            pick(word(P65Words.FAR))
            pick(word(P65Words.NEAR))
            go()
            assertEquals(listOf(Order.Move("stall", "lamps.near")), walk.view.order.moves)
            assertEquals("bridge", walk.corner?.at)
            assertNull(walk.way)
            assertNull(walk.near)
        }

    /** A button that does nothing says why. */
    @Test
    fun theButtonSaysWhatIsStillToBeDecided() =
        play(StreetSample.walk()) { walk ->
            assertSays(P65Words.WHICH)
            pick("Past the lamp maker")
            assertSays(P65Words.HOW)
            pick(word(P65Words.NEAR))
            assertSays(P65Words.GO)
            go()
            assertEquals("bridge", walk.corner?.at)
            assertSays(P65Words.WHICH)
        }

    @Test
    fun aWayCanBeTouchedOnThePlan() =
        play(StreetSample.walk()) { walk ->
            nodes().single { it.description == "Into the cloth market" }.activate()
            assertEquals("cloth", walk.way)
        }

    @Test
    fun howCloseHeWalksIsInReachWithLargeLetters() =
        spokenScreen(
            { tightDesk { followScene(StreetSample.walk(), StreetSample.plan, "Stay behind the umbrella.") } },
        ) {
            for (word in listOf(P65Words.NEAR, P65Words.FAR, P65Words.WHICH)) assertInReach(word(word))
        }

    /** Close, the picture is narrow and he is large. He feels the distance, for no number says it. */
    @Test
    fun closeBringsTheStreetsNearerAndFarShowsAllOfThem() =
        play(StreetSample.walk()) {
            fun apart(): Float {
                val (one, other) = listOf("Past the lamp maker", "Into the cloth market").map { way -> pin(way) }
                return (one - other).getDistance()
            }
            val before = apart()
            pick(word(P65Words.FAR))
            val far = apart()
            pick(word(P65Words.NEAR))
            assertTrue(far < before && before < apart(), "$far, $before, ${apart()}")
            assertTrue(apart() > far * 2)
        }

    private fun SpokenScreen.pin(way: String): Offset = nodes().single { it.description == way }.boundsInRoot.center

    /** To be told at every corner that all is well would be a hint. At the end it is what he has reached. */
    @Test
    fun thatHeIsStillInSightIsSaidOnlyAtTheEnd() =
        play(StreetSample.walk("lamps.near", "steps.far")) { walk ->
            val still = word(P65Words.SIGHT)
            assertTrue(nodes().none { still in it.label })
            pick("To the shed")
            pick(word(P65Words.FAR))
            go()
            assertTrue(walk.view.run.over)
            assertTrue(nodes().any { it.label == still }, "${nodes().map { it.label }}")
        }

    @Test
    fun aNameThatAMarkCoversOrTheEdgeCutsIsLeftOut() {
        val lens = PlanLens(PlanLook.whole(StreetSample.plan.frame))
        lens.map(StreetSample.plan.frame, Size(100f, 80f))
        lens.taken = listOf(IntRect(40, 40, 60, 60))
        assertTrue(lens.shows(Rect(0f, 0f, 30f, 10f)))
        assertFalse(lens.shows(Rect(30f, 30f, 50f, 45f)))
        assertFalse(lens.shows(Rect(80f, 0f, 101f, 10f)))
        assertFalse(lens.shows(Rect(0f, 75f, 20f, 81f)))
    }

    @Test
    fun marksGiveWayByTheShortestStepAndLieOnNoOther() {
        val room = Constraints(maxWidth = 100, maxHeight = 50)
        val size = IntSize(20, 10)
        val first = freePlace(Offset(50f, 25f), size, emptyList(), room)
        assertEquals(IntRect(40, 20, 60, 30), first)
        val second = freePlace(Offset(50f, 28f), size, listOf(first), room)
        assertEquals(IntRect(40, 30, 60, 40), second)
        val third = freePlace(Offset(50f, 31f), size, listOf(first, second), room)
        assertEquals(IntRect(40, 40, 60, 50), third)
        assertEquals(IntRect(0, 0, 20, 10), freePlace(Offset(-9f, -9f), size, emptyList(), room))
    }

    @Test
    fun thePlayerNeverStandsOnTheManHeFollows() {
        val he = Offset(50f, 50f)
        assertEquals(Offset(50f, 80f), Offset(50f, 60f).apart(he, 30f))
        assertEquals(Offset(50f, 90f), Offset(50f, 90f).apart(he, 30f))
        assertEquals(he, he.apart(he, 30f))
    }

    @Test
    fun aStepCannotBeTakenBack() =
        play(StreetSample.walk("lamps.near")) { walk ->
            val before = walk.view
            walk.take("cloth")
            assertNull(walk.way)
            assertNull(StreetSample.next(before, Order.Move("stall", "cloth.far")))
            assertTrue(nodes().none { it.label == "Into the cloth market" })
            assertEquals(before, walk.view)
        }

    @Test
    fun theRingTakesThePlaceOfTheDotWhereHeWasLastSeen() {
        val walk = StreetSample.walk("lamps.near")
        assertFalse(walk.lost)
        assertEquals("bridge", walk.spot)
        play(walk) {
            pick("Over the bridge")
            pick(word(P65Words.FAR))
            go()
            assertTrue(walk.lost)
            assertEquals("bridge", walk.spot)
            assertEquals("well", walk.corner?.at)
            assertSays(P65Words.LOST)
            pick("To the shed")
            pick(word(P65Words.FAR))
            go()
            assertFalse(walk.lost)
            assertEquals("well", walk.spot)
        }
    }

    @Test
    fun whoeverNoticedIsNamedAndHeLooksBackOnce() =
        play(StreetSample.walk("lamps.near", "steps.near")) { walk ->
            assertTrue(nodes().any { it.label.startsWith(word(P65Words.SEEN_BY, "name" to "The ferryman")) })
            assertTrue(nodes().any { word(P65Words.LOOKED) in it.label })
            pick("To the shed")
            pick(word(P65Words.NEAR))
            go()
            assertTrue(walk.view.run.over)
            assertSays(P65Words.SEEN)
            assertTrue(nodes().none { word(P65Words.LOOKED) in it.label })
        }

    @Test
    fun aLostWalkEndsAtItsCornerAndAnswersOnce() =
        play(StreetSample.walk("cloth.near"), plan = null) { walk ->
            pick("Over the bridge")
            pick(word(P65Words.NEAR))
            go()
            assertNull(walk.corner)
            assertSays(P65Words.GONE)
            assertTrue(nodes().none { it.label == "To the shed" })
            assertNull(walk.given)
            pick(word(P65Words.ON))
            assertEquals(walk.view.order, walk.given)
        }

    @Test
    fun nothingOfTheCornersAheadIsOnTheScreen() =
        play(StreetSample.walk()) {
            val said = nodes().joinToString { it.label }
            assertTrue("The umbrella stops at the shoes" in said)
            for (later in listOf("coin", "bridge", "one lamp", "Along")) assertFalse(later in said, said)
        }

    private fun play(
        walk: Walk,
        plan: FloorPlan? = StreetSample.plan,
        play: SpokenScreen.(Walk) -> Unit,
    ) = spokenScreen({ fieldDesk { followScene(walk, plan, "Stay behind the umbrella.") } }) { play(walk) }

    private fun SpokenScreen.go() {
        nodes().single { it.label in steps }.let { if (it.clickable) it.activate() }
    }

    private fun SpokenScreen.assertSays(key: String) {
        assertTrue(nodes().any { word(key) in it.label }, "${nodes().map { it.label }}")
    }

    private fun word(
        key: String,
        vararg values: Pair<String, String>,
    ): String = words.text(key, *values)
}
