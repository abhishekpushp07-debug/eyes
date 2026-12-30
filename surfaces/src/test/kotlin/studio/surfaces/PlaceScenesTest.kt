package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomPoint
import studio.surfaces.place.point
import studio.surfaces.place.scene
import studio.ui.phone.plan.PlanLayout

@Suppress("MagicNumber") // Metres of the store room and pixels of a phone.
internal class PlaceScenesTest {
    private val place = StoreRoomPlace.place
    private val scene = StoreRoomPlace.scene

    @Test
    fun aPlaceKeepsItsNamesLevelsAndMetres() {
        assertEquals(listOf("ground", "loft"), scene.levels.map { it.id })
        assertEquals(2.65, scene.levels.last().base, 1e-9)
        assertEquals(ScenePoint(5.2, 4.65, 3.8), scene.size)
        val eye = scene.stands.first { it.id == "d" }.eye
        assertEquals(ScenePoint(3.0, 4.15, -0.45), eye)
        val names = place.things.spots.map { it.id } + place.stands.map { it.id } + place.things.tape.map { it.id }
        assertEquals(names, scene.holds.map { it.id })
    }

    @Test
    fun aHouseIsAsHighAsItIsFromItsCellarOn() {
        val ground = place.floors.first()
        val cellar = FloorPlan("cellar", ground.frame.copy(base = -250, height = 230), ground.walls)
        val deep = PlaceRef(place.id, place.label, listOf(cellar) + place.floors, place.stands, place.things).scene()
        assertEquals(7.15, deep.size.y, 1e-9)
        assertEquals(listOf("cellar", "ground", "loft"), deep.levels.map { it.id })
    }

    /** A cross is thin, a finger is not. */
    @Test
    fun inTheModelACrossIsTakenAHandBesideItAndNoFarther() {
        val viewer = FakeScene3d().openPlace(scene)
        viewer.attach(1080, 1440)
        viewer.firstFrame()
        viewer.go(PlaceView.Inside("b"))
        val sight = viewer.sight.value
        val cross = scene.holds.first { it.id == "crate-a" }.at
        for ((aside, taken) in mapOf(0.0 to true, 0.15 to true, 0.3 to false)) {
            val finger = checkNotNull(sight.project(cross - sight.look.right * aside))
            val names = runBlocking { viewer.pick((finger.x * 1080).toFloat(), (finger.y * 1440).toFloat()) }
            assertEquals("$aside", taken, "crate-a" in names)
        }
    }

    /** The drawing gives way to the model and nothing moves: walls lie on their lines and things on their places. */
    @Test
    fun theDrawnPlanLiesOnTheModelSeenFromAbove() {
        for (size in listOf(Size(1080f, 1440f), Size(1080f, 1800f), Size(1600f, 900f))) {
            val viewer = FakeScene3d().openPlace(scene)
            viewer.attach(size.width.toInt(), size.height.toInt())
            for (floor in place.floors) {
                viewer.go(PlaceView.Above(floor.id))
                val sight = viewer.sight.value
                val layout = PlanLayout(floor.frame, size)

                fun apart(
                    up: Int,
                    points: List<RoomPoint>,
                ) = points.maxOf { room ->
                    val seen = checkNotNull(sight.project(place.point(room.copy(up = up))))
                    val drawn = layout.toPicture(room.at)
                    (Offset((seen.x * size.width).toFloat(), (seen.y * size.height).toFloat()) - drawn).getDistance()
                }
                val walls = floor.walls.flatMap { listOf(it.from, it.to) }.map { RoomPoint(floor.id, it, 0) }
                assertTrue("walls ${apart(floor.frame.height, walls)}", apart(floor.frame.height, walls) < 0.1f)
                val things =
                    place.things.spots
                        .map { it.at }
                        .filter { it.floor == floor.id }
                assertTrue("things ${apart(0, things)}", apart(0, things) < size.maxDimension / 200)
            }
        }
    }
}
