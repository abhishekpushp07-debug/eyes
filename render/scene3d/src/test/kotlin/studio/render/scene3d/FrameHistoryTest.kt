package studio.render.scene3d

import com.google.android.filament.Renderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.render.scene3d.filament.FrameCosts

internal class FrameHistoryTest {
    private val orbit = FrameCosts(FIRST * VSYNC)

    @Test
    fun overlappingBatchesCountOnlySubmittedOrbitWork() {
        val first = frame(FIRST).apply { gpuFrameDuration = BUDGET }
        val second = frame(SECOND).apply { endFrame = beginFrame + BUDGET.inc() }
        val last = frame(LAST).apply { backendEndFrame = backendBeginFrame + BUDGET.dec() }
        orbit.read(arrayOf(second, first, frame(OPEN)), INITIAL_COUNT)
        orbit.end = PINCH * VSYNC
        orbit.read(arrayOf(frame(PINCH), last, second), INITIAL_COUNT)
        assertEquals(listOf(BUDGET, BUDGET.inc(), BUDGET.dec()), orbit.complete(SUBMITTED))
    }

    @Test
    fun missingOrUnsupportedTimingsInvalidateTheTrial() {
        val unavailable = frame(SECOND).apply { gpuFrameDuration = Renderer.FrameInfo.INVALID }
        orbit.read(arrayOf(unavailable, frame(FIRST)), PARTIAL_COUNT)
        assertThrows(IllegalStateException::class.java) { orbit.complete(PARTIAL_COUNT.toLong()) }
        assertThrows(IllegalStateException::class.java) { orbit.complete(SUBMITTED) }
    }

    private fun frame(id: Int): Renderer.FrameInfo =
        Renderer.FrameInfo().apply {
            frameId = id
            vsync = VSYNC * id
            beginFrame = vsync
            endFrame = vsync + WORK
            backendBeginFrame = vsync
            backendEndFrame = vsync + WORK
            gpuFrameDuration = WORK
        }

    private companion object {
        const val OPEN = 1
        const val FIRST = 2
        const val SECOND = 3
        const val LAST = 5
        const val PINCH = 6
        const val SUBMITTED = 3L
        const val PARTIAL_COUNT = 2
        const val INITIAL_COUNT = 3
        const val VSYNC = 8_333_333L
        const val WORK = 4_000_000L
        const val BUDGET = 8_300_000L
    }
}
