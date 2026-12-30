package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceHold
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlacePictures
import studio.script.model.ir.ImageRegion
import studio.script.model.scene.StandPicture
import studio.surfaces.place.RoundMath
import studio.surfaces.place.close
import studio.surfaces.place.line
import studio.surfaces.place.names
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

@Suppress("MagicNumber") // A strip of 2880 by 800 columns and rows, pixels of a phone, degrees and metres.
internal class RoundMathTest {
    private val store = StoreRoomPlace.scene
    private val rise = tan(Math.toRadians(37.5))

    private fun round(stand: PlaceStand) = RoundMath(stand, 2880, 800)

    private fun pictures(
        stand: String,
        width: Int = 1080,
        height: Int = 1440,
        scene: PlaceScene = store,
    ) = PlacePictures(scene, turns = true).apply {
        picture(width, height)
        go(PlaceView.Inside(stand))
    }

    private fun PlaceSight.at(
        x: Double,
        y: Double,
    ) = through(PicturePoint(x, y))

    @Test
    fun theRoundOpensAsWideAndAsHighAsTheStill() {
        for (stand in store.stands) {
            val sight = pictures(stand.id).sight.value
            assertEquals(stand.still, sight)
            val strip = round(stand)
            val across = strip.strip(sight.at(1.0, 0.5)).x - strip.strip(sight.at(0.0, 0.5)).x
            assertEquals(2 * Math.toDegrees(atan(rise * 0.75)), across * 360, 1e-9)
            assertEquals(1 / 3.0, strip.strip(sight.at(0.5, 1 / 3.0)).y, 1e-12)
            for (y in listOf(0.0, 1.0)) assertTrue(strip.strip(sight.at(0.5, y)).y in 0.0..1.0)
        }
    }

    /** What is drawn and what is touched are two ways of reckoning. They must meet within a pixel. */
    @Test
    fun everyFacetStandsWhereTheLensOfTheModelPutsIt() {
        val stand = store.stands.first()
        for ((width, height) in listOf(1080 to 1440, 1600 to 900)) {
            val pictures = pictures(stand.id, width, height)
            repeat(9) {
                pictures.turn(-217f, 0f)
                val sight = pictures.sight.value
                var seen = 0
                val facets = mutableListOf<ClosedRange<Float>>()
                round(stand).seen(sight, Size(width.toFloat(), height.toFloat())) { columns, onto ->
                    val (from, to) = listOf(0, columns.count()).map { onto.map(Offset(it.toFloat(), 267f)).x }
                    facets += from..to
                    for (column in 0..columns.count() step 6) {
                        for (row in listOf(40, 267, 700)) {
                            val lens = sight.project(sight.eye + way(stand, columns.first + column, row)) ?: continue
                            val drawn = onto.map(Offset(column.toFloat(), row.toFloat()))
                            assertEquals(lens.x * width, drawn.x.toDouble(), 1.0)
                            assertEquals(lens.y * height, drawn.y.toDouble(), 1.0)
                            seen++
                        }
                    }
                }
                assertTrue("$seen", seen > 100)
                facets.sortBy { it.start }
                val edges = facets.first().start to facets.last().endInclusive
                assertTrue("the picture ends at $edges", edges.first <= 0f && edges.second >= width)
                for ((one, next) in facets.zipWithNext()) assertEquals(one.endInclusive, next.start, 0.1f)
            }
        }
    }

    private fun way(
        stand: PlaceStand,
        column: Int,
        row: Int,
    ): ScenePoint {
        val turned = Math.toRadians(stand.facing) + (column / 2880.0 - 0.5) * 2 * PI
        return ScenePoint(sin(turned), (1 / 3.0 - row / 800.0) * 2 * PI * 800 / 2880, -cos(turned))
    }

    @Test
    fun oneFullTurnReturnsToTheSamePixel() {
        val stand = store.stands[1]
        val pictures = pictures(stand.id)
        val before = pictures.sight.value
        val turn = 1080 * 360 / (2 * Math.toDegrees(atan(rise * 0.75)))
        repeat(16) { pictures.turn((turn / 16).toFloat(), 3f) }
        val after = pictures.sight.value
        val corner = PicturePoint(0.0, 1.0)
        assertEquals(
            round(stand).strip(before.through(corner)).x * 2880,
            round(stand).strip(after.through(corner)).x * 2880,
            0.01,
        )
        assertEquals(before.look.tilt, after.look.tilt, 0.0)
    }

    @Test
    fun aThingAcrossTheSeamIsFoundFromBothSides() {
        val behind = PlaceStand("here", ScenePoint(0.0, 1.5, 0.0), 0.0)
        val box = PlaceHold("box", ScenePoint(0.0, 1.0, 3.0), 0.3)
        val hidden = PlaceHold("hidden", box.at, 0.3)
        val room =
            PlaceScene(
                store.asset,
                store.size,
                listOf(PlaceLevel("low", 0.0, 2.5)),
                listOf(behind),
                listOf(box, hidden),
            )
        val half = StandPicture(store.asset, listOf(ImageRegion("box", "rect", listOf(0.96, 0.38, 0.04, 0.1), null)))
        val pictures = pictures("here", scene = room)
        repeat(4) { pictures.turn((1080 * 45 / (2 * Math.toDegrees(atan(rise * 0.75)))).toFloat(), 0f) }
        val sight = pictures.sight.value
        val point = checkNotNull(sight.project(box.at))
        val seams = mutableSetOf<Boolean>()
        for (aside in listOf(-0.03, 0.03)) {
            val finger = PicturePoint(point.x + aside, point.y)
            val at = round(behind).strip(sight.through(finger))
            seams += at.x > 0.5
            assertEquals(listOf("box"), half.names(at, room, sight, finger))
        }
        assertEquals(setOf(true, false), seams)
        assertEquals(emptyList<String>(), half.names(PicturePoint(0.5, 0.4), room, sight, PicturePoint(0.1, 0.1)))
    }

    private fun StandPicture.names(
        at: PicturePoint,
        room: PlaceScene,
        sight: PlaceSight,
        finger: PicturePoint,
    ) = names(at, room.close(sight, finger, 0.05))

    @Test
    fun aRegionOfAnyShapeIsHitInsideAndMissedOutside() {
        val shapes =
            listOf(
                ImageRegion("circle", "circle", listOf(0.5, 0.5, 0.1), null),
                ImageRegion("corner", "polygon", listOf(0.4, 0.4, 0.6, 0.4, 0.4, 0.6), null),
                ImageRegion("rect", "rect", listOf(0.3, 0.3, 0.4, 0.4), null),
            )
        val picture = StandPicture(store.asset, shapes)
        assertEquals(listOf("circle", "corner", "rect"), picture.names(PicturePoint(0.45, 0.46), emptyList()))
        assertEquals(listOf("rect"), picture.names(PicturePoint(0.62, 0.62), emptyList()))
        assertEquals(emptyList<String>(), picture.names(PicturePoint(0.8, 0.5), listOf("nowhere")))
        val beside = picture.names(PicturePoint(0.62, 0.62), listOf("circle"))
        assertEquals("what lies under the finger goes before its neighbour", listOf("rect", "circle"), beside)
    }

    /** The camera of the app against the pictures of the baker: what a stand sees lies where its region is. */
    @Test
    fun everyRegionOfTheStoreRoomLiesWhereTheCameraSeesItsPoint() {
        // In the round of c the ladder is touched on its marker alone, because it would cover the thing behind it.
        val onItsMarker = listOf("c" to "ladder")
        var checked = 0
        for ((stand, point) in store.stands.zip(StoreRoomPlace.place.stands)) {
            val shots = checkNotNull(point.pictures)
            for (region in shots.still.regions) {
                val at = checkNotNull(stand.still.project(hold(region.id)))
                assertTrue("${stand.id} ${region.id} $at", region.id in shots.still.names(at, emptyList()))
                checked++
            }
            val round = checkNotNull(shots.round)
            for (region in round.regions.filter { stand.id to it.id !in onItsMarker }) {
                val at = round(stand).strip(hold(region.id) - stand.eye)
                assertTrue("round ${stand.id} ${region.id} $at", region.id in round.names(at, emptyList()))
                checked++
            }
        }
        assertTrue("$checked", checked > 50)
    }

    private fun hold(id: String) = store.holds.first { it.id == id }.at

    @Test
    fun aLineEndsBeforeTheEyeAndNotBehindIt() {
        val sight = store.stands.first().still
        val ahead = sight.eye + sight.look.ahead * 2.0
        val back = sight.eye - sight.look.ahead * 2.0 + sight.look.right
        assertNull(sight.line(back, back + sight.look.right))
        val (from, to) = checkNotNull(sight.line(ahead, back))
        assertEquals(0.5, from.x, 1e-9)
        assertTrue(to.x > 1.0)
    }
}
