package studio.render.scene3d

import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.render.scene3d.api.PlaceHold
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.filament.FilamentScene3d

/** On a phone: the store room of the fixture comes in time, answers a touch, rests and gives everything back. */
@Suppress("MagicNumber") // Metres and degrees of the store room.
class PlaceLifecycleTest {
    private val storeRoom =
        PlaceScene(
            AssetId("storeroom"),
            ScenePoint(5.2, 4.65, 3.8),
            listOf(PlaceLevel("ground", 0.0, 2.5), PlaceLevel("loft", 2.65, 2.0)),
            listOf(PlaceStand("a", ScenePoint(3.15, 1.6, -0.35), 318.0)),
            listOf(PlaceHold("square", ScenePoint(0.9, 0.0, -2.05), 0.6)),
        )

    @Test
    fun openingAndClosingAPlaceReturnsToTheWarmedBaseline() =
        runBlocking {
            withScene(file = "storeroom.glb") { scene ->
                visit(scene)
                val baseline = scene.live
                repeat(CYCLES) { index ->
                    visit(scene)
                    assertEquals("cycle $index", baseline, scene.live)
                }
            }
        }

    private suspend fun visit(scene: FilamentScene3d) =
        reader().use { target ->
            val start = SystemClock.elapsedRealtime()
            scene.openPlace(storeRoom).use { viewer ->
                viewer.go(PlaceView.Inside("a"))
                viewer.attach(target.surface, SIDE, SIDE)
                viewer.awaitModel()
                val taken = SystemClock.elapsedRealtime() - start
                assertTrue("first frame after $taken ms", taken < FIRST_FRAME_MS)
                val spot = checkNotNull(viewer.sight.value.project(storeRoom.holds.single().at))
                val names =
                    withTimeout(FIRST_FRAME_MS) { viewer.pick((spot.x * SIDE).toFloat(), (spot.y * SIDE).toFloat()) }
                assertEquals(listOf("square"), names)
                viewer.go(PlaceView.Inside("a"), PlaceLook(90.0))
                delay(STEP_MS)
                val count = viewer.frameCount
                delay(REST_MS)
                assertEquals("frames at rest", count, viewer.frameCount)
            }
        }

    private companion object {
        const val CYCLES = 20
        const val FIRST_FRAME_MS = 2_000L
        const val STEP_MS = 1_000L
        const val REST_MS = 500L
    }
}
