package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.fx.depth.DepthTuning

class DepthTuningTest {
    private val step = ByteArray(16 * 8) { if (it % 16 < 8) 0 else -1 }
    private val sharp = DepthTuning.prepare(16, 8, step, 1f)

    @Test fun peakGradientCapsMotionAtEqualRangeAndStrength() {
        val ramp = ByteArray(16 * 8) { ((it % 16) * 17).toByte() }
        val smooth = DepthTuning.prepare(16, 8, ramp, 1f)
        assertTrue(smooth.amplitude in 0.9f..1f)
        assertEquals(0.25f, sharp.amplitude, 0f)
        assertTrue(sharp.amplitude < smooth.amplitude)
        assertEquals(0.125f, DepthTuning.prepare(16, 8, step, 0.5f).factor(0.75f, 0.5f), 0f)
    }

    @Test fun fadeUsesFrameEdgesEvenWhenTheMapIsCropped() {
        fun weight(u: Float, v: Float) = sharp.factor(u, v, 0.75f, 0.5f)
        for (edge in listOf(0f, 1f)) {
            assertEquals(0f, weight(edge, 0.5f), 0f)
            assertEquals(0f, weight(0.5f, edge), 0f)
        }
        assertEquals(0.125f, weight(0.025f, 0.5f), 0f)
        assertEquals(0.25f, weight(0.05f, 0.5f), 0f)
    }

    @Test fun eachVetoIndependentlyRestoresStillImageAndCanClear() {
        val vetoes = listOf(
            sharp.frame(true, true, false, false),
            sharp.frame(false, false, false, false),
            sharp.frame(false, true, true, false),
            sharp.frame(false, true, false, true),
        )
        for (frame in vetoes) {
            assertFalse(frame.enabled)
            assertEquals(0f, frame.factor(0.75f, 0.5f), 0f)
        }
        assertTrue(sharp.frame(false, true, false, false).enabled)
    }

    @Test fun bothSidesOfVerticalAndHorizontalStepsStayFixedThroughInterpolation() {
        val values = ByteArray(8) { if (it < 4) 64 else -64 }
        val horizontal = DepthTuning.prepare(1, 8, values, 1f)
        val vertical = DepthTuning.prepare(8, 1, values, 1f)
        for (i in 0..16) {
            val coord = (3.5f + i / 16f) / 8f
            assertEquals(0f, horizontal.factor(0.5f, coord), 0f)
            assertEquals(0f, vertical.factor(coord, 0.5f), 0f)
        }
        assertTrue(horizontal.factor(0.5f, 0.75f) > horizontal.factor(0.5f, 0.25f))
        assertTrue(vertical.factor(0.25f, 0.5f) > 0f)
    }

    @Test fun mapIsSnapshottedAndInvalidInputLeavesLevelZero() {
        step.fill(0)
        assertEquals(0.25f, sharp.factor(0.75f, 0.5f), 0f)
        assertFalse(DepthTuning.prepare(16, 8, step, 1f).enabled)
        assertFalse(DepthTuning.prepare(1, 1, null, 1f).enabled)
        assertFalse(DepthTuning.prepare(Int.MAX_VALUE, Int.MAX_VALUE, byteArrayOf(1), 1f).enabled)
        assertFalse(DepthTuning.prepare(12, 8, step, 1f).enabled)
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, 1.01f)) {
            assertFalse(DepthTuning.prepare(2, 1, byteArrayOf(0, -1), bad).enabled)
        }
        assertEquals(0f, sharp.factor(Float.NaN, 0.5f), 0f)
        assertEquals(0f, sharp.factor(0.75f, 0.5f, 0.75f, Float.NEGATIVE_INFINITY), 0f)
    }
}
