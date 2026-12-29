package studio.surfaces.field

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
internal class FollowSceneTest {
    private val words = Words.of("en")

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

    @Test
    fun aWayCanBeTouchedOnThePlan() =
        play(StreetSample.walk()) { walk ->
            nodes().single { it.description == "Into the cloth market" }.activate()
            assertEquals("cloth", walk.way)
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
        nodes().single { it.label == word(P65Words.GO) }.let { if (it.clickable) it.activate() }
    }

    private fun SpokenScreen.assertSays(key: String) {
        assertTrue(nodes().any { word(key) in it.label }, "${nodes().map { it.label }}")
    }

    private fun word(
        key: String,
        vararg values: Pair<String, String>,
    ): String = words.text(key, *values)
}
