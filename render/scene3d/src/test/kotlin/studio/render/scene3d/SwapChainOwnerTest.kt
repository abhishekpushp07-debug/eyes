package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.host.RenderSize
import studio.render.scene3d.host.SurfaceDriver
import studio.render.scene3d.host.SwapChainOwner

internal class SwapChainOwnerTest {
    private val calls = mutableListOf<String>()
    private var duringCreate: () -> Unit = {}
    private var duringProjection: () -> Unit = {}
    private val driver =
        object : SurfaceDriver<Unit, Unit> {
            override fun create(surface: Unit) {
                calls += "create"
                duringCreate()
            }

            override fun viewportAndProjection(
                chain: Unit,
                size: RenderSize,
            ) {
                calls += "${size.width}x${size.height}"
                duringProjection()
            }

            override fun flushAndWait() {
                calls += "flush"
            }

            override fun destroy(chain: Unit) {
                calls += "destroy"
            }
        }

    @Test
    fun resizeAndDestroy() {
        val owner = SwapChainOwner(driver)
        val landscape = RenderSize(LONG_EDGE, SHORT_EDGE)
        owner.attach(Unit, RenderSize(PIXEL, PIXEL))
        owner.resize(landscape)
        owner.resize(landscape)
        owner.resize(RenderSize(SHORT_EDGE, LONG_EDGE))
        owner.frameSubmitted()
        owner.close()
        owner.close()
        owner.resize(landscape)
        assertEquals("create 1x1 640x480 480x640 flush destroy flush", calls.joinToString(" "))

        calls.clear()
        duringCreate = owner::close
        owner.attach(Unit, landscape)
        owner.close()
        assertEquals("create destroy flush", calls.joinToString(" "))

        calls.clear()
        duringCreate = {}
        duringProjection = owner::close
        owner.attach(Unit, landscape)
        duringProjection = {}
        owner.attach(Unit, landscape)
        owner.close()
        assertEquals("create 640x480 destroy flush create 640x480 destroy flush", calls.joinToString(" "))
    }

    @Test
    fun dimensionsPreserveAspectAndSkipZeroLayouts() {
        val capped = RenderSize(HALF_CAP, CAP)
        assertEquals(capped, SwapChainOwner.dimensions(CAP, DOUBLE_CAP, MID))
        assertEquals(RenderSize(SCALED_LONG, SCALED_SHORT), SwapChainOwner.dimensions(LONG_EDGE, SHORT_EDGE, MID))
        assertNull(SwapChainOwner.dimensions(EMPTY, LONG_EDGE, FULL))
        assertNull(SwapChainOwner.dimensions(PIXEL, PIXEL, Double.NaN))
        val narrow = requireNotNull(SwapChainOwner.dimensions(Int.MAX_VALUE, PIXEL, FULL))
        assertTrue(narrow.width <= CAP && narrow.height == PIXEL)
    }

    private companion object {
        const val CAP = 1440
        const val HALF_CAP = 720
        const val DOUBLE_CAP = 2880
        const val LONG_EDGE = 640
        const val SHORT_EDGE = 480
        const val SCALED_LONG = 544
        const val SCALED_SHORT = 408
        const val PIXEL = 1
        const val EMPTY = 0
        const val FULL = 1.0
        const val MID = 0.85
    }
}
