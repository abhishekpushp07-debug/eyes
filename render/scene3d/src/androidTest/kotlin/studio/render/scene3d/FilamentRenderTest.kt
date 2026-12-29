package studio.render.scene3d

import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.render.scene3d.api.CameraPose
import studio.render.scene3d.api.ModelHotspot
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.SceneViewer
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.filament.FilamentScene3d

internal const val SIDE = 256
internal const val TICK_MS = 16L
internal const val LIMIT_MS = 6_000L
private const val BUFFER_COUNT = 3
private const val RADIUS_MM = 30.0
private const val CENTRE = 128f
private const val FRONT = 0.0
private const val RIGHT = 90.0
private const val BACK = 180.0
private const val LEFT = -90.0
private const val RED = 0
private const val GREEN = 1
private const val BLUE = 2
private const val RGB = 3
private const val MASK = 255
private const val MIN = 118
private const val MAX = 138
private const val CHANNEL_GAP = 10
private const val SAMPLES = (MAX - MIN) * (MAX - MIN)

internal fun fixture(yaw: Double = FRONT): ModelRef =
    ModelRef(
        AssetId("box"),
        camera = CameraPose(yaw = yaw),
        hotspots = listOf("front", "back").map { ModelHotspot(it, RegionId(it), RADIUS_MM, it) },
    )

internal suspend fun withScene(
    beforeRead: () -> Unit = {},
    file: String = "box.glb",
    verify: suspend (FilamentScene3d) -> Unit,
) = withContext(Dispatchers.Main) {
    val test = InstrumentationRegistry.getInstrumentation()
    val scene =
        FilamentScene3d(test.targetContext, {
            beforeRead()
            test.context.assets
                .open(file)
                .use { it.readBytes() }
        })
    try {
        verify(scene)
    } finally {
        scene.close()
    }
}

internal fun reader(): ImageReader = ImageReader.newInstance(SIDE, SIDE, PixelFormat.RGBA_8888, BUFFER_COUNT)

internal suspend fun SceneViewer.awaitModel() {
    val status = withTimeout(LIMIT_MS) { state.first { it !is ViewerState.Loading } }
    assertEquals(ViewerState.Showing, status)
}

class FilamentRenderTest {
    @Test
    fun facesAndVisibleSurfaceMatchAtFourYaws() =
        runBlocking {
            withScene { scene ->
                for (yaw in listOf(FRONT, RIGHT, BACK, LEFT)) {
                    reader().use { target ->
                        scene.open(fixture(yaw)).use { viewer ->
                            viewer.attach(target.surface, SIDE, SIDE)
                            viewer.awaitModel()
                            val channels = withTimeout(LIMIT_MS) { target.channels() }
                            verifyFace(yaw, channels)
                            val part = withTimeout(LIMIT_MS) { viewer.pick(CENTRE, CENTRE) }
                            val expected = mapOf(FRONT to "front", BACK to "back")[yaw]
                            assertEquals("yaw=$yaw", expected, part?.value)
                        }
                    }
                }
            }
        }

    private suspend fun ImageReader.channels(): IntArray {
        while (true) {
            val image = acquireLatestImage()
            if (image != null) return image.use { it.averageCentre() }
            delay(TICK_MS)
        }
    }

    private fun Image.averageCentre(): IntArray {
        val plane = planes.first()
        val sums = IntArray(RGB)
        for (y in MIN until MAX) {
            for (x in MIN until MAX) {
                val pixel = y * plane.rowStride + x * plane.pixelStride
                for (c in sums.indices) sums[c] += plane.buffer[pixel + c].toInt() and MASK
            }
        }
        return IntArray(RGB) { sums[it] / SAMPLES }
    }

    private fun verifyFace(
        yaw: Double,
        channels: IntArray,
    ) {
        val r = channels[RED]
        val g = channels[GREEN]
        val b = channels[BLUE]
        val contrast =
            when (yaw) {
                FRONT -> r - maxOf(g, b)
                RIGHT -> g - maxOf(r, b)
                BACK -> b - maxOf(r, g)
                else -> minOf(r, g) - b
            }
        assertTrue("yaw=$yaw RGB=$r,$g,$b", contrast > CHANNEL_GAP)
    }
}
