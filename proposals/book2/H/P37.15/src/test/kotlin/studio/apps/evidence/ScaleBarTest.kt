package studio.apps.evidence

import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.ObjectPair.*
import studio.apps.evidence.`object`.pairedScaleBar
import studio.apps.evidence.`object`.projectedSpanPx
import studio.apps.evidence.`object`.scaleBar
import studio.render.scene3d.api.ViewPose

internal class ScaleBarTest {
    @Test fun cameraZoomMatchesTheLocalizedLabelAtThreeDistances() {
        val labels = listOf("10 mm", "20 mm", "50 mm")
        for ((index, distance) in listOf(0.04, 0.08, 0.16).withIndex()) {
            // Normalize the camera to one side. At 90 degrees vertical FOV the view is 2d high.
            val span = projectedSpanPx(1.0, distance / 0.085, 90.0, 1600)
            val bar = scaleBar(true, 0.085, span, 600) { "${(it * 1000).roundToInt()} mm" }!!
            assertEquals(labels[index], bar.label)
            val labelMetres = bar.label.substringBefore(" ").toDouble() / 1000
            val expected = 800 * labelMetres / distance
            assertEquals(expected, bar.widthPx, 0.02 * expected)
            assertTrue(bar.widthPx in 120.0..300.0)
        }
    }

    @Test fun absentOrDisabledBindingSkipsLabelAndDraw() {
        for (enabled in listOf(null, false)) {
            assertNull(scaleBar(enabled, 0.085, 510.0, 600) { error("no label") })
        }
    }

    @Test fun usesLargestFittingStepAtAndEitherSideOfBoundaries() {
        for (step in listOf(0.001, 0.002, 0.005, 0.01, 0.1, 1.0, 2.0, 5.0, 10.0, 100.0)) {
            for (factor in listOf(0.999999, 1.0, 1.000001)) {
                val span = 500 / step * factor
                val bar = scaleBar(true, 1.0, span, 1000) { "unit" }!!
                assertTrue(bar.widthPx in 200.0..500.0)
                assertEquals(bar.metres * span, bar.widthPx, 1e-8)
                if (factor <= 1.0) assertEquals(step, bar.metres, step * 1e-10)
                else assertTrue(bar.metres < step)
            }
        }
    }

    private val pose = ViewPose(0f, 0f, 1f, null, 0f, 0f)
    private val a = Item("a", 0.085, pose, listOf(Still("s1", pose)), null)
    private val b = Item("b", 0.017, pose, listOf(Still("s2", pose)), null)
    private val viewer = BufferViewer({ error("no rig") }, { _, _ -> null }, { _, _, _, _ -> false })

    @Test fun oneBarMatchesBothStillsAtEachZoom() {
        ObjectPair(a, b, Tier.Floor, viewer).use { pair ->
            for ((span, label) in listOf(340.0 to "50 mm", 680.0 to "20 mm", 1360.0 to "10 mm")) {
                val frames = pair.frames(span)
                assertEquals(listOf("s1", "s2"), frames.map { it.still })
                var calls = 0
                val bar = pairedScaleBar(true, a, b, frames, 600) {
                    calls++
                    "${(it * 1000).roundToInt()} mm"
                }!!
                assertEquals(1, calls)
                assertEquals(label, bar.label)
                assertEquals(bar.widthPx, frames[1].spanPx * bar.metres / b.metres, 1e-8)
            }
        }
    }

    @Test fun noSharedBarForMissingOrMismatchedStills() {
        val missing = b.copy(stills = emptyList())
        ObjectPair(a, missing, Tier.Floor, viewer).use { pair ->
            val frames = pair.frames(340.0)
            assertNull(pairedScaleBar(true, a, missing, frames, 600) { error("missing") })
            var picked: String? = null
            pair.pick(Side.Upper, 340.0, { "region" }) { asset, _ -> picked = asset }
            assertEquals("a", picked)
        }
        val frames = listOf(Frame("a", pose, 340.0, false, "s1"), Frame("b", pose, 68.0, false, "s2"))
        for (bad in listOf(
            frames.reversed(), frames.take(1), emptyList(),
            listOf(frames[0], frames[1].copy(still = "s1")),
            listOf(frames[0], frames[1].copy(pose = pose.copy(state = "other"))),
        )) {
            assertNull(pairedScaleBar(true, a, b, bad, 600) { error("wrong pair") })
        }
    }

    @Test fun staleZoomOrInvalidSpanCannotProduceASharedLabel() {
        ObjectPair(a, b, Tier.Floor, viewer).use { pair ->
            val first = pair.frames(340.0)
            val second = pair.frames(680.0)
            for (span in listOf(second[1].spanPx, first[1].spanPx + 0.1, 0.0, -1.0, Double.NaN, Double.MAX_VALUE)) {
                val mixed = listOf(first[0], first[1].copy(spanPx = span))
                assertNull(pairedScaleBar(true, a, b, mixed, 600) { error("unmatched") })
            }
            assertNotNull(pairedScaleBar(true, a, b, second, 600) { "unit" })
        }
    }

    @Test fun pairRespectsAbsentBindingAndMissingUnit() {
        ObjectPair(a, b, Tier.Floor, viewer).use { pair ->
            val frames = pair.frames(340.0)
            for (enabled in listOf(null, false)) {
                assertNull(pairedScaleBar(enabled, a, b, frames, 600) { error("disabled") })
            }
            assertNull(pairedScaleBar(true, a, b, frames, 600) { null })
        }
    }

    @Test fun invalidGeometryAndMissingUnitsLeaveNoBar() {
        for (bad in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertEquals(0.0, projectedSpanPx(1.0, bad, 70.0, 800), 0.0)
            assertEquals(0.0, projectedSpanPx(1.0, 2.0, bad, 800), 0.0)
            assertNull(scaleBar(true, bad, 1.0, 600) { error("invalid") })
            assertNull(scaleBar(true, 1.0, bad, 600) { error("invalid") })
        }
        assertEquals(0.0, projectedSpanPx(1.0, 1.0, 180.0, 800), 0.0)
        assertNull(scaleBar(true, 1.0, 1.0, 0) { "u" })
        assertNull(scaleBar(true, 1.0, 1.0, 600) { null })
        assertNull(scaleBar(true, 1.0, 1.0, 600) { " " })
    }
}
