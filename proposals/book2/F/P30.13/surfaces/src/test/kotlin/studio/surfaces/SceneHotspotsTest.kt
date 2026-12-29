package studio.surfaces

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.compare.ImagePoint
import studio.surfaces.scene.SceneHotspots

internal class SceneHotspotsTest {
    private val image = AssetId("backdrop")
    private val handles = mapOf("right" to 0, "left" to 2, "middle" to 1)
    private val points = mapOf("left" to 0.25f, "middle" to 0.5f, "right" to 0.75f)
    private val targets = mutableListOf<Target.Hotspot>()
    private val picks = mutableListOf<Int>()
    private var lookups = 0
    private var misses = 0

    private fun surface(
        decoded: AssetId? = image,
        map: Map<String, Int> = handles,
        inHand: Boolean = true,
        heavy: Boolean = false,
    ): SceneHotspots<Int> {
        val rows = listOf(0, 2, 1).map { DecisionRow(it, "Row $it") }
        return SceneHotspots(
            DecisionSheet(DecisionPrompt(null, "Q"), rows), image, decoded, inHand, heavy, false, map,
            hit = { point, _ ->
                lookups++
                points.keys.singleOrNull { ImagePoint(points.getValue(it), 0.5f) == point }
            },
            sendRow = picks::add,
            submit = targets::add,
            miss = { misses++ },
        )
    }

    @Test fun eachRegionWaitsForItsOwnConfirmationAndMapsToTheSameOptionAsRows() {
        for ((name, x) in points) {
            val scene = surface()
            assertTrue(scene.freezeDepth)
            assertTrue(scene.collapsed)
            assertNull(scene.options)
            val point = ImagePoint(x, 0.5f)
            val before = lookups
            scene.tap(point)
            val stale = assertNotNull(scene.ring)
            scene.tap(point)
            assertFalse(scene.confirm(stale))
            assertEquals(before, lookups)
            val current = assertNotNull(scene.ring)
            assertTrue(scene.confirm(current))
            assertFalse(scene.confirm(current))
            assertFalse(scene.freezeDepth)
            assertEquals(Target.Hotspot(image, name), targets.last())
            val fallback = surface()
            fallback.tap(point)
            val abandoned = assertNotNull(fallback.ring)
            fallback.expand()
            assertFalse(fallback.confirm(abandoned))
            assertNotNull(fallback.options).tap(handles.getValue(name))
        }
        assertEquals(listOf(2, 1, 0), picks)
        assertEquals(picks, targets.map { handles.getValue(it.region) })
        assertEquals(3, lookups)
        assertEquals(0, misses)
    }

    @Test fun aMissChargesOnlyThroughToolPolicyAndLeavesTheQuestionActive() {
        val scene = surface()
        scene.tap(ImagePoint(0f, 0f))
        val action = assertNotNull(scene.ring)
        assertTrue(scene.confirm(action))
        assertFalse(scene.confirm(action))
        assertNull(scene.ring)
        assertEquals(1, misses)
        assertTrue(targets.isEmpty() && picks.isEmpty() && scene.freezeDepth)
    }

    @Test fun theRingTracksTheImageDuringBoundedPanAndZoom() {
        val scene = surface()
        scene.transform(4f, ImagePoint(7f, 0f))
        assertEquals(2f, scene.pose.scale)
        assertEquals(0.5f, scene.pose.pan.x)
        scene.tap(ImagePoint(0.5f, 0.5f))
        val ring = assertNotNull(scene.ring)
        assertEquals(ImagePoint(0.25f, 0.5f), ring)
        scene.transform(0.5f, ImagePoint(0.4f, 0.4f))
        scene.transform(Float.NaN, ImagePoint(0f, 0f))
        assertEquals(ring, scene.pose.screen(ring))
        assertTrue(scene.confirm(ring))
        assertEquals("left", targets.single().region)
    }

    @Test fun unavailableOrIncorrectPicturesAndInvalidBindingsKeepRowsUsable() {
        for (scene in listOf(surface(null), surface(AssetId("other")), surface(map = mapOf("left" to 0)),
            surface(inHand = false), surface(map = mapOf("left" to 0, "right" to 0, "middle" to 1)))) {
            scene.tap(ImagePoint(0.5f, 0.5f))
            assertNull(scene.ring)
            assertNotNull(scene.options).tap(0)
        }
        assertEquals(List(5) { 0 }, picks)
        assertEquals(0, lookups)
        val heavy = assertNotNull(surface(heavy = true).options)
        heavy.tap(0)
        assertTrue(heavy.asking)
    }

    @Test fun retriesCannotResubmitATriedRowOrReviveAnOldRing() {
        val scene = surface()
        val point = ImagePoint(0.5f, 0.5f)
        scene.tap(point)
        scene.confirm(assertNotNull(scene.ring))
        assertTrue(scene.retry(setOf(1)))
        scene.tap(point)
        scene.confirm(assertNotNull(scene.ring))
        assertTrue(scene.collapsed)
        scene.tap(ImagePoint(0.75f, 0.5f))
        val stale = assertNotNull(scene.ring)
        scene.dispose()
        assertFalse(scene.confirm(stale))
        assertNull(scene.ring)
        assertFalse(scene.freezeDepth)
        assertEquals("middle", targets.single().region)
    }
}
