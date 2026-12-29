package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.scene.RoomPoint
import studio.surfaces.place.point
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
