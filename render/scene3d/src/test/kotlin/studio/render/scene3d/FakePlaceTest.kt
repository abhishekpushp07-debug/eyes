package studio.render.scene3d

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.fake.FakePlace
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.fake.FakeViewer3d

@Suppress("MagicNumber") // Metres and degrees in the room of PlaceFixture, and points of a 300 by 400 picture.
internal class FakePlaceTest {
    private fun open(): FakePlace =
        FakeScene3d(Availability.NotProbed).openPlace(room).apply {
            attach(WIDTH, HEIGHT)
            firstFrame()
        }

    private suspend fun FakePlace.ahead() = pick(WIDTH / 2f, (HEIGHT * sight.value.horizon).toFloat())

    @Test
    fun aPickReturnsTheHoldInFrontFirst() =
        runTest {
            val viewer = open()
            viewer.go(PlaceView.Inside("a"))
            assertEquals(listOf("near", "far"), viewer.ahead())
            viewer.go(PlaceView.Inside("b"))
            assertEquals(listOf("far", "near"), viewer.ahead())
            viewer.go(PlaceView.Inside("a"), PlaceLook(90.0))
            assertEquals(listOf("side"), viewer.ahead())
            assertEquals(emptyList<String>(), viewer.pick(0f, 0f))
        }

    @Test
    fun aPickMissesWhatIsBehindThePlayerOrOutOfReach() =
        runTest {
            val viewer = open()
            viewer.go(PlaceView.Inside("b"), PlaceLook(0.0))
            assertEquals("both things on this line are behind", emptyList<String>(), viewer.ahead())
            viewer.go(PlaceView.Inside("a"))

            suspend fun beside(metres: Double): List<String> {
                val at = checkNotNull(viewer.sight.value.project(ScenePoint(3.0 + metres, 1.5, -2.0)))
                return viewer.pick((at.x * WIDTH).toFloat(), (at.y * HEIGHT).toFloat())
            }
            assertEquals(listOf("near"), beside(0.15))
            assertEquals(emptyList<String>(), beside(0.3))
        }

    @Test
    fun aPinchStepsInAndOutWithoutAnyFrame() {
        val viewer = open()
        viewer.zoom(0.5f)
        assertTrue(viewer.view.value is PlaceView.Inside)
        viewer.zoom(1.3f)
        assertEquals(PlaceView.Outside, viewer.view.value)
    }

    @Test
    fun aFingerToTheLeftTurnsToWhatStandsAtTheRight() {
        val viewer = open()
        viewer.go(PlaceView.Inside("a"))
        viewer.turn(-WIDTH / 2f, 0f)
        assertTrue(viewer.sight.value.look.heading in 1.0..90.0)
    }

    @Test
    fun everyCallAfterCloseDoesNothing() =
        runTest {
            val viewer = open()
            viewer.go(PlaceView.Inside("a"))
            val before = viewer.sight.value
            viewer.close()
            viewer.go(PlaceView.Above("low"))
            viewer.turn(WIDTH / 2f, 0f)
            viewer.release(90f, 0f)
            viewer.zoom(2f)
            viewer.reset()
            viewer.level("low")
            viewer.tape(true)
            viewer.attach(WIDTH, HEIGHT)
            viewer.firstFrame()
            viewer.fail("late")
            assertEquals(emptyList<String>(), viewer.ahead())
            assertEquals(PlaceView.Inside("a"), viewer.view.value)
            assertEquals(before, viewer.sight.value)
            assertEquals(ViewerState.Showing, viewer.state.value)
            assertEquals(listOf<Any?>("high", false, 0, 1L), viewer.run { listOf(level, tape, width, frameCount) })
        }

    @Test
    fun failingKeepsTheLastView() =
        runTest {
            val viewer = open()
            viewer.go(PlaceView.Inside("b"), PlaceLook(150.0, 10.0))
            viewer.fail("memory")
            assertEquals(ViewerState.Failed(room.asset, "memory"), viewer.state.value)
            assertEquals(PlaceView.Inside("b"), viewer.view.value)
            assertEquals(PlaceLook(150.0, 10.0), viewer.sight.value.look)
            assertEquals(emptyList<String>(), viewer.ahead())
        }

    @Test
    fun namesThePlaceDoesNotHaveChangeNothing() {
        val viewer = open()
        viewer.go(PlaceView.Inside("a"))
        viewer.go(PlaceView.Inside("nobody"))
        viewer.go(PlaceView.Above("cellar"))
        viewer.level("cellar")
        assertEquals(PlaceView.Inside("a"), viewer.view.value)
        assertEquals("high", viewer.level)
    }

    @Test
    fun aSceneThatOnlyKnowsObjectsRefusesAPlace() {
        val scene =
            object : Scene3d {
                override val availability = FakeScene3d().availability

                override fun open(model: ModelRef) = FakeViewer3d(model)
            }
        assertTrue(scene.openPlace(room).state.value is ViewerState.Failed)
        assertTrue(FakeScene3d(Availability.Unavailable("gles")).openPlace(room).state.value is ViewerState.Failed)
    }

    @Test
    fun aPointAndTheWayOfTheFingerAgree() {
        val sight =
            room.stands
                .first()
                .still
                .copy(look = PlaceLook(30.0, -20.0))
        for (point in listOf(PicturePoint(0.5, 0.5), PicturePoint(0.1, 0.9), PicturePoint(0.8, 0.2))) {
            val seen = checkNotNull(sight.project(sight.eye + sight.through(point) * 3.0))
            assertEquals(point.x, seen.x, 1e-9)
            assertEquals(point.y, seen.y, 1e-9)
        }
        assertNull(sight.project(sight.eye - sight.look.ahead))
        val right =
            checkNotNull(
                room.stands
                    .first()
                    .still
                    .project(ScenePoint(4.0, 2.0, -3.0)),
            )
        assertTrue(right.x > 0.5 && right.y < 0.5)
    }

    private companion object {
        const val WIDTH = 300
        const val HEIGHT = 400
    }
}
