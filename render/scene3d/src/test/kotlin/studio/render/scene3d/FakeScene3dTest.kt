package studio.render.scene3d

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelHotspot
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.fake.FakeScene3d
import studio.render.scene3d.filament.ModelPreflight
import studio.render.scene3d.filament.NativeHandles
import studio.render.scene3d.filament.Resource
import studio.render.scene3d.filament.TextureCaps
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertFailsWith

internal class FakeScene3dTest {
    private val front = ModelHotspot("front", RegionId("a"), RADIUS, "Front")
    private val back = ModelHotspot("back", RegionId("b"), RADIUS, "Back")
    private val model = ModelRef(AssetId("box"), hotspots = listOf(front, back))

    @Test
    fun orbitAndPickOnlyVisibleFace() =
        runTest {
            val scene = FakeScene3d(Availability.NotProbed)
            val viewer = scene.open(model)
            assertEquals(Availability.Ready, scene.availability.value)
            viewer.attach(SIDE, SIDE)
            assertNull(viewer.pick(CENTER, CENTER))
            viewer.firstFrame()
            assertEquals(front.region, viewer.pick(CENTER, CENTER))
            viewer.orbit(SIDE.toFloat(), CORNER)
            assertEquals(back.region, viewer.pick(CENTER, CENTER))
            assertNull(viewer.pick(CORNER, CORNER))
            viewer.reset()
            assertEquals(front.region, viewer.pick(CENTER, CENTER))
            viewer.close()
            assertNull(viewer.pick(CENTER, CENTER))
        }

    @Test
    fun refusalIsTerminalAndKeepsAssetId() {
        val viewer = FakeScene3d(Availability.Unavailable("gles")).open(model)
        viewer.firstFrame()
        assertEquals(ViewerState.Failed(model.asset, "gles"), viewer.state.value)
        assertTrue(FakeScene3d().open(model).state.value is ViewerState.Loading)
    }

    @Test
    fun productionPreflightAcceptsFixtureAndRejectsTruncationBeforeNativeAllocation() {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/mini/assets/models/box.glb")
        val bytes = Files.readAllBytes(path)
        val check = ModelPreflight(TextureCaps(astc = false, etc2 = true, maxAnisotropy = FILTER), reference = false)
        assertTrue(check.inspect(bytes).formats.isEmpty())
        assertFailsWith<IllegalArgumentException> { check.inspect(bytes.copyOf(bytes.lastIndex)) }
    }

    @Test
    fun nativeHandleGroupsDisposePartialStateInOrderEvenIfOneReleaseFails() {
        val events = mutableListOf<String>()
        val handles = NativeHandles()
        handles.keep("renderer", Resource.RENDERER) { events += it }
        handles.keep("material", Resource.ASSETS) { events += it }
        handles.keep("buffer", Resource.ASSETS) {
            events += it
            error("simulated buffer failure")
        }
        handles.keep("entity", Resource.ASSETS) { events += it }
        handles.keep("view", Resource.VIEWS) { events += it }
        assertFailsWith<IllegalStateException> { handles.close() }
        handles.close()
        assertEquals(listOf("view", "entity", "buffer", "material", "renderer"), events)
    }

    private companion object {
        const val FILTER = 1
        const val SIDE = 200
        const val CENTER = 100f
        const val CORNER = 0f
        const val RADIUS = 10.0
    }
}
