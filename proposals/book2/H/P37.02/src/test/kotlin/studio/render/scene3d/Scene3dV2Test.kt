package studio.render.scene3d

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.render.scene3d.api.*
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.fake.FakeScene3dV2

internal class Scene3dV2Test {
    private val front = ModelHotspot("a", RegionId("a"), 1.0, "A")
    private val back = ModelHotspot("b", RegionId("b"), 1.0, "B")
    private val base = ModelRef(AssetId("sample"), hotspots = listOf(front, back))
    private val model = ModelRefV2(base, listOf("a", "b"), LightMode.HELD, 0.2f)
    private val scene = FakeScene3dV2()

    @Test
    fun roundTripPreservesPickAndPixels() = runBlocking {
        val spots = mutableListOf(front, back)
        val viewer = scene.open(model.copy(base = base.copy(hotspots = spots)))
        spots.clear()
        viewer.attach(200, 200)
        viewer.firstFrame()
        viewer.orbit(200f, 50f)
        viewer.zoom(2f)
        viewer.state("b")
        viewer.light(350f, 5f)
        val saved = viewer.pose()
        assertEquals(ViewPose(-180f, 45f, 7.2f, "b", 350f, 5f), saved)
        val pixels = checkNotNull(viewer.snapshot(17, 9))
        assertEquals(153, pixels.size)
        viewer.reset()
        assertEquals(front.region, viewer.pick(100f, 100f))
        assertFalse(pixels.contentEquals(viewer.snapshot(17, 9)))
        viewer.restore(saved)
        assertEquals(saved, viewer.pose())
        assertEquals(back.region, viewer.pick(100f, 100f))
        assertArrayEquals(pixels, viewer.snapshot(17, 9))
    }

    @Test
    fun invalidRestoreIsAtomicAndInputsAreDetached() {
        val ids = mutableListOf("a", "b")
        val viewer = scene.open(model.copy(states = ids))
        ids.clear()
        viewer.state("b")
        val before = viewer.pose()
        assertEquals("b", before.state)
        viewer.restore(before.copy(state = "a", distance = Float.NaN))
        viewer.restore(before.copy(state = "a", lightElevation = 90f))
        viewer.restore(before.copy(state = null, yaw = 90f))
        viewer.light(Float.POSITIVE_INFINITY, 8f)
        viewer.state("unknown")
        assertEquals(before, viewer.pose())
        val fixed = scene.open(ModelRefV2(base))
        val home = fixed.pose()
        fixed.light(2f, 6f)
        fixed.restore(home.copy(lightAzimuth = 2f, yaw = 30f))
        assertEquals(home, fixed.pose())
    }

    @Test
    fun captureRequiresVisibleFrameAndBoundedSize() = runBlocking {
        val viewer = scene.open(model)
        viewer.attach(10, 10)
        assertNull(viewer.snapshot(1, 1))
        viewer.firstFrame()
        assertNull(viewer.snapshot(Int.MAX_VALUE, Int.MAX_VALUE))
        assertNull(viewer.snapshot(0, 1))
        viewer.visible(false)
        assertNull(viewer.snapshot(1, 1))
        viewer.visible(true)
        assertNotNull(viewer.snapshot(1, 1))
        viewer.detach()
        assertNull(viewer.snapshot(1, 1))
        viewer.attach(10, 10)
        viewer.fail("lost")
        assertNull(viewer.snapshot(1, 1))
        viewer.close()
        assertNull(viewer.snapshot(1, 1))
    }

    @Test
    fun originalClientPathAndUnavailableViewer() = runBlocking {
        val client: Scene3d = scene
        val old = client.open(base)
        assertFalse(old is Viewer3dV2)
        assertTrue(old.state.value is ViewerState.Loading)
        old.close()
        val unavailable = FakeScene3dV2(FakeScene3d(Availability.Unavailable("offline"))).open(model)
        unavailable.attach(10, 10)
        unavailable.firstFrame()
        assertNull(unavailable.snapshot(1, 1))
        assertTrue(scene.open(model.copy(longestMetres = -1f)).state.value is ViewerState.Failed)
    }
}
