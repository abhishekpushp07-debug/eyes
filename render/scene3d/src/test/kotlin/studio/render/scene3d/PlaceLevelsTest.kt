package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.PlaceLevels
import studio.render.scene3d.pick.Hotspot
import studio.render.scene3d.pick.HotspotMath
import studio.render.scene3d.pick.Point3

@Suppress("MagicNumber") // Metres in the room of PlaceFixture.
internal class PlaceLevelsTest {
    private val levels = PlaceLevels(room)
    private val outside = ScenePoint(3.0, 9.0, 5.0)

    private fun shown(
        view: PlaceView,
        eye: ScenePoint = outside,
    ) = levels.shown(view, eye).map { it.id }

    @Test
    fun fromOutsideTheRoofComesOffDownToTheChosenLevel() {
        assertEquals(listOf("low", "high"), shown(PlaceView.Outside))
        levels.choose("low")
        assertEquals(listOf("low"), shown(PlaceView.Outside))
        levels.choose("cellar")
        assertEquals(listOf("low"), shown(PlaceView.Outside))
        assertEquals(listOf("low", "high"), shown(PlaceView.Above("high")))
    }

    @Test
    fun insideAFloorAboveIsThereAsSoonAsTheEyeIsUnderIt() {
        val stand = PlaceView.Inside("a")
        assertEquals(listOf("low"), shown(stand))
        assertEquals(listOf("low", "high"), shown(stand, ScenePoint(3.0, 1.5, -0.5)))
        assertEquals(listOf("low", "high"), shown(PlaceView.Inside("c")))
    }

    @Test
    fun whatStandsOnAHiddenLevelIsHiddenWithIt() {
        levels.choose("low")
        val seen = levels.shown(PlaceView.Outside, outside)
        assertTrue(levels.hold(seen, ScenePoint(1.0, 1.5, -1.0)))
        assertFalse(levels.hold(seen, ScenePoint(1.0, 2.5, -1.0)))
        assertFalse(levels.hold(seen, ScenePoint(1.0, 4.0, -1.0)))
        assertFalse("a hair into the floor", levels.hold(seen, ScenePoint(1.0, 2.495, -1.0)))
    }

    @Test
    fun aTouchFindsTheSmallestHoldFirstAndThenTheNearest() {
        val holds =
            listOf(
                Hotspot("wide", Point3(0.0, 0.0, 0.0), 900.0),
                Hotspot("farther", Point3(0.3, 0.0, 0.0), 400.0),
                Hotspot("nearer", Point3(0.1, 0.0, 0.0), 400.0),
                Hotspot("elsewhere", Point3(5.0, 0.0, 0.0), 400.0),
            )
        assertEquals(listOf("nearer", "farther", "wide"), HotspotMath.hits(Point3(0.0, 0.0, 0.0), holds))
        assertEquals(emptyList<String>(), HotspotMath.hits(null, holds))
    }
}
