package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlaceCamera
import kotlin.math.atan
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

@Suppress("MagicNumber") // Pixels of a 3:4 picture, degrees, metres and seconds.
internal class PlaceCameraTest {
    /** How far the way of the look passes by the middle of the place. */
    private fun PlaceSight.misses(): Double {
        val way = middle - eye
        val along = maxOf(0.0, way dot look.ahead)
        return (way - look.ahead * along).let { sqrt(it dot it) }
    }

    @Test
    fun tenThousandGesturesKeepThePlaceInThePictureAndTheEyeAboveTheFloor() {
        val random = Random(68)
        val camera = camera()
        var closest = Double.MAX_VALUE
        var stepsIn = 0
        repeat(10_000) {
            val before = camera.view
            camera.gesture(random)
            if (before == PlaceView.Outside && camera.view is PlaceView.Inside) stepsIn++
            if (random.nextInt(4) > 0) camera.advance(random.nextDouble(0.0, 0.2))
            val sight = camera.sight()
            closest = minOf(closest, sight.eye.y)
            assertTrue("the look passes by the place at $it", sight.misses() <= sqrt(77.0) / 2 + EDGE)
            if (camera.view == PlaceView.Outside && !camera.moving) {
                val seen = checkNotNull(sight.project(middle))
                assertEquals(0.5, seen.x, EDGE)
                assertEquals(0.5, seen.y, EDGE)
            }
            val lens = camera.view(sight)
            assertTrue(lens.near > 0 && lens.far > lens.near && lens.angle in 9.0..90.0)
        }
        assertTrue("$closest", closest >= 0.1 - EDGE)
        assertTrue("$stepsIn", stepsIn > 100)
        camera.frames(1.0 / 60)
        assertFalse(camera.moving)
    }

    private fun PlaceCamera.gesture(random: Random) {
        fun some(limit: Double) = random.nextDouble(-limit, limit)
        when (random.nextInt(9)) {
            0, 1, 2 -> {
                turn(some(WIDTH), some(HEIGHT))
            }

            3, 4 -> {
                release(some(2_000.0), some(2_000.0))
            }

            5, 6 -> {
                zoom(random.nextDouble(0.5, 1.6))
            }

            7 -> {
                go(random.view(), PlaceLook(some(900.0), some(200.0)).takeIf { random.nextBoolean() })
            }

            else -> {
                if (random.nextInt(10) >
                    0
                ) {
                    reset()
                } else {
                    picture(random.nextDouble(90.0, 900.0), random.nextDouble(90.0, 900.0))
                }
            }
        }
    }

    private fun Random.view(): PlaceView =
        listOf(
            PlaceView.Outside,
            PlaceView.Inside(room.stands.random(this).id),
            PlaceView.Above(room.levels.random(this).id),
        ).random(this)

    @Test
    fun atAStandTheCameraIsTheCameraOfTheStill() {
        for (stand in room.stands) {
            val camera = at(stand.id)
            assertEquals(stand.still, camera.sight())
            val lens = camera.view(camera.sight())
            assertEquals(75.0, lens.angle, 0.0)
            assertEquals(listOf(stand.eye.x, stand.eye.y, stand.eye.z), lens.eye.toList())
        }
        val looksRight = at("c").sight()
        assertEquals(1.0, looksRight.look.ahead.x, EDGE)
        assertTrue(checkNotNull(looksRight.project(ScenePoint(3.0, 4.0, -3.0))).x < 0.5)
    }

    /** The numbers of the baked stills: 3:4, 75 degrees, level, the horizon one third from the top. */
    @Test
    fun theHorizonOfAStillLiesAThirdFromTheTopAndUprightLinesStayUpright() {
        val rise = tan(Math.toRadians(37.5))
        for (stand in room.stands) {
            val sight = at(stand.id).sight()
            val ahead = stand.eye + sight.look.ahead * 2.0
            val level = checkNotNull(sight.project(ahead))
            assertEquals(1 / 3.0, level.y, EDGE)
            val aside = ahead + sight.look.right * 0.7
            val high = checkNotNull(sight.project(aside + ScenePoint(0.0, 0.5, 0.0)))
            val low = checkNotNull(sight.project(aside + ScenePoint(0.0, -1.2, 0.0)))
            assertEquals(high.x, low.x, EDGE)
            assertEquals(1 / 3.0 - 0.5 / (4 * rise), high.y, EDGE)
            assertEquals(1 / 3.0 + 1.2 / (4 * rise), low.y, EDGE)
            assertEquals(0.5 + 0.7 / (4 * rise * 0.75), low.x, EDGE)
        }
    }

    /** What the renderer is told must be what marks and touches are reckoned with, in the middle of a step as well. */
    @Test
    fun theEdgesForTheRendererAreThoseOfTheSight() {
        val camera = camera()
        camera.go(PlaceView.Inside("a"))
        repeat(5) {
            camera.advance(0.09)
            camera.turn(9.0, 5.0)
            val sight = camera.sight()
            val lens = camera.view(sight)
            for (corner in listOf(PicturePoint(0.0, 0.0), PicturePoint(1.0, 1.0))) {
                val way = sight.through(corner) * lens.near
                assertEquals(
                    if (corner.x ==
                        0.0
                    ) {
                        -lens.right(sight.aspect)
                    } else {
                        lens.right(sight.aspect)
                    },
                    way dot sight.look.right,
                    EDGE,
                )
                assertEquals(if (corner.y == 0.0) lens.top else lens.bottom, way dot sight.look.up, EDGE)
            }
        }
        assertEquals(2 / 3.0, camera.view(camera.sight()).run { top / (near * tan(Math.toRadians(37.5))) }, EDGE)
    }

    @Test
    fun inEveryShapeOfPictureTheWholeStillIsSeen() {
        val still = room.stands.first().still
        val edges =
            listOf(0.0 to 0.0, 1.0 to 1.0, 0.0 to 1.0).map { (x, y) ->
                still.eye +
                    still.through(PicturePoint(x, y))
            }
        for ((width, height) in listOf(300.0 to 400.0, 300.0 to 480.0, 400.0 to 400.0, 800.0 to 400.0)) {
            val camera = camera().apply { picture(width, height) }
            camera.goAndArrive(PlaceView.Inside("a"))
            assertTrue("$width by $height", camera.sight().holds(edges))
        }
    }

    @Test
    fun oneWidthOfThePictureTurnsByItsAngleInsideAndByHalfATurnOutside() {
        val across = 2 * Math.toDegrees(atan(tan(Math.toRadians(37.5)) * 0.75))
        val inside = at("a")
        val leftEdge = inside.sight().run { eye + through(PicturePoint(0.0, 0.5)) }
        inside.turn(WIDTH, 0.0)
        assertEquals(360 - across, inside.sight().look.heading, EDGE)
        assertEquals(1.0, checkNotNull(inside.sight().project(leftEdge)).x, EDGE)
        inside.turn(-WIDTH, HEIGHT / 3)
        val high = Math.toDegrees(atan(2 / 3.0 * tan(Math.toRadians(37.5))) + atan(4 / 3.0 * tan(Math.toRadians(37.5))))
        assertEquals(
            PlaceLook(0.0, (high / 3).roundTo()),
            inside.sight().look.run {
                PlaceLook(heading.roundTo(), tilt.roundTo())
            },
        )
        val outside = camera()
        val before = outside.sight().look.heading
        outside.turn(WIDTH, 0.0)
        assertEquals(180.0, outside.sight().look.heading - before, EDGE)
    }

    private fun Double.roundTo() = Math.round(this * 1e6) / 1e6 % 360

    @Test
    fun theNearSideOfTheModelFollowsTheFinger() {
        val camera = camera()
        val sight = camera.sight()
        val near = middle - PlaceLook(sight.look.heading).ahead * 1.0
        val before = checkNotNull(sight.project(near))
        camera.turn(20.0, 20.0)
        val after = checkNotNull(camera.sight().project(near))
        assertTrue("$before $after", after.x > before.x && after.y > before.y)
    }

    @Test
    fun aFlickGlidesInItsDirectionAndRestsWithinHalfASecondAtAnyFrameRate() {
        val ends =
            listOf(1.0 / 30, 1.0 / 60, 1.0 / 144).map { frame ->
                val camera = at("a")
                camera.release(-180.0, 0.0)
                val first = camera.sight().look.heading
                camera.advance(0.001)
                // The first moment has the speed of the finger: one width a second.
                assertEquals(59.84, (camera.sight().look.heading - first) / 0.001, 0.2)
                assertTrue(camera.frames(frame) * frame <= 0.5)
                camera.sight().look.heading
            }
        ends.forEach { assertEquals(59.84 / 6, it, 0.001) }
        val slow = at("a")
        slow.release(3.0, 3.0)
        assertFalse(slow.moving)
    }

    @Test
    fun aFingerCatchesAGlideAndAThrowStopsAtTheLimit() {
        val camera = camera()
        camera.release(300.0, 0.0)
        camera.advance(0.1)
        camera.turn(0.0, 0.0)
        assertFalse(camera.moving)
        camera.release(0.0, 180.0)
        var last = camera.sight().look.tilt
        while (camera.advance(0.01)) {
            val tilt = camera.sight().look.tilt
            assertTrue(tilt <= last && tilt >= -80)
            last = tilt
        }
        assertEquals(-65.0, camera.sight().look.tilt, EDGE)
        camera.release(0.0, 180.0)
        camera.frames(0.01)
        assertEquals(-80.0, camera.sight().look.tilt, EDGE)
    }

    @Test
    fun fromEverySideTheWholePlaceIsInThePicture() {
        for ((width, height) in listOf(300.0 to 400.0, 300.0 to 650.0, 600.0 to 300.0)) {
            val camera = camera().apply { picture(width, height) }
            for (heading in 0..350 step 10) {
                for (tilt in listOf(-80.0, -35.0, -12.0)) {
                    camera.go(PlaceView.Outside, PlaceLook(heading.toDouble(), tilt))
                    camera.frames(0.1)
                    assertTrue("$heading $tilt", camera.sight().holds(corners()))
                }
            }
        }
    }
}
