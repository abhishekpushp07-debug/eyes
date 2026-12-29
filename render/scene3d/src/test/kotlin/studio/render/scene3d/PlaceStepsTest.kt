package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlaceCamera
import kotlin.math.abs

@Suppress("MagicNumber") // Pixels of a 3:4 picture, degrees, metres and seconds.
internal class PlaceStepsTest {
    @Test
    fun aPinchGrowsTheModelThenStepsToTheStandInTheMiddle() {
        val outside = PlaceLook(0.0, -20.0)
        val stands =
            listOf("far" to 1.0, "near" to -1.0).map { (id, way) ->
                PlaceStand(id, middle + outside.ahead * way, 90.0)
            }
        val aside = PlaceStand("aside", ScenePoint(1.0, 1.5, -0.1), 0.0)
        val camera = PlaceCamera(room.copy(stands = stands + aside)).apply { picture(WIDTH, HEIGHT) }
        camera.go(PlaceView.Outside, outside)
        camera.frames(0.01)
        camera.zoom(0.7)
        assertEquals(PlaceView.Outside, camera.view)
        assertFalse(camera.moving)
        camera.zoom(0.8)
        assertEquals(PlaceView.Inside("near"), camera.view)
        camera.zoom(0.8)
        camera.zoom(1.5)
        camera.frames(0.01)
        assertEquals(stands.last().eye, camera.sight().eye)
        assertEquals(PlaceLook(0.0), camera.sight().look)
        camera.turn(WIDTH, 0.0)
        val heading = camera.sight().look.heading
        camera.zoom(0.5)
        camera.zoom(1.1)
        assertEquals(PlaceView.Inside("near"), camera.view)
        camera.zoom(1.1)
        assertEquals(PlaceView.Outside, camera.view)
        camera.frames(0.01)
        assertEquals(heading, camera.sight().look.heading, EDGE)
        assertTrue(camera.sight().holds(corners()))
    }

    @Test
    fun aPinchKeepsTheHeadingAndAChosenStandLooksTheWayOfItsStill() {
        for (heading in 0..350 step 50) {
            val camera = camera()
            camera.go(PlaceView.Outside, PlaceLook(heading.toDouble(), -35.0))
            camera.frames(0.01)
            camera.zoom(0.5)
            camera.frames(0.01)
            val stand = room.stands.first { PlaceView.Inside(it.id) == camera.view }
            assertEquals(PlaceSight(stand.eye, PlaceLook(heading.toDouble()), 75.0, 0.75, 1 / 3.0), camera.sight())
            camera.reset()
            camera.frames(0.01)
            assertEquals(stand.still, camera.sight())
        }
    }

    @Test
    fun aPinchNeverStepsOntoALevelThatIsLiftedOff() {
        val camera = camera()
        camera.stands = room.stands.filter { it.id == "c" }
        camera.zoom(0.5)
        assertEquals(PlaceView.Inside("c"), camera.view)
        val closed = camera()
        closed.stands = emptyList()
        closed.zoom(0.1)
        assertEquals(PlaceView.Outside, closed.view)
        assertTrue(closed.sight().holds(listOf(middle)))
    }

    @Test
    fun aFingerTakesTheHeadDuringAStepAndTheFeetArrive() {
        val camera = at("a")
        camera.turn(0.0, HEIGHT)
        camera.go(PlaceView.Inside("b"))
        camera.advance(0.1)
        val before = camera.sight().look
        camera.turn(-30.0, 0.0)
        assertEquals(5.984, abs(camera.sight().look.heading - before.heading), 0.001)
        assertEquals(before.tilt, camera.sight().look.tilt, EDGE)
        camera.frames(0.01)
        assertEquals(room.stands[1].eye, camera.sight().eye)
        assertEquals(185.984, camera.sight().look.heading, 0.001)
        assertEquals(0.0, camera.sight().look.tilt, EDGE)
    }

    @Test
    fun fromAboveTheTopOfTheDrawingIsUpAndTheLevelFits() {
        val camera = camera()
        camera.goAndArrive(PlaceView.Above("low"))
        val sight = camera.sight()
        val top = checkNotNull(sight.project(ScenePoint(3.0, 2.5, -4.0)))
        val left = checkNotNull(sight.project(ScenePoint(0.0, 2.5, -2.0)))
        assertEquals(0.5, top.x, EDGE)
        assertEquals(0.06, left.x, EDGE)
        assertTrue(top.y < 0.5)
        assertEquals((0.5 - left.x) * WIDTH / 3, (0.5 - top.y) * HEIGHT / 2, EDGE)
        camera.turn(WIDTH, HEIGHT)
        camera.release(300.0, 300.0)
        assertEquals(sight, camera.sight())
        camera.zoom(0.8)
        assertTrue(camera.view is PlaceView.Inside)
    }

    @Test
    fun reducedMotionCutsAndAtRestNothingIsDrawn() {
        val camera = camera()
        assertFalse(camera.advance(0.016))
        camera.reset()
        assertFalse(camera.advance(0.016))
        camera.cuts = true
        camera.go(PlaceView.Inside("b"), PlaceLook(200.0, 70.0))
        assertEquals(PlaceLook(200.0, 50.0), camera.sight().look)
        camera.release(300.0, 0.0)
        assertFalse(camera.moving)
        camera.zoom(1.2)
        assertEquals(PlaceView.Outside, camera.view)
        assertFalse(camera.moving)
    }

    @Test
    fun brokenNumbersAndUnknownNamesChangeNothing() {
        val camera = at("a")
        val before = camera.sight()
        camera.turn(Double.NaN, 1.0)
        camera.release(Double.POSITIVE_INFINITY, 0.0)
        camera.zoom(Double.NaN)
        camera.zoom(-1.0)
        camera.picture(0.0, 100.0)
        camera.go(PlaceView.Inside("nobody"))
        camera.go(PlaceView.Above("cellar"))
        camera.go(PlaceView.Inside("a"), PlaceLook(Double.NaN, 0.0))
        camera.advance(Double.NaN)
        assertEquals(before, camera.sight())
        assertNotNull(before.project(room.holds.first().at))
    }
}
