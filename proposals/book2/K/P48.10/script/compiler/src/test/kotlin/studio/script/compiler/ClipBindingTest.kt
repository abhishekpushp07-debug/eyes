package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.media.video.host.FrameClock
import studio.script.compiler.assets.ClipFacts
import studio.script.compiler.bind.ClipAnchor
import studio.script.compiler.bind.ClipBinding
import studio.script.compiler.bind.ClipCapture
import studio.script.compiler.bind.ClipRegion
import studio.script.compiler.bind.RegionSample

internal val sampleClip = ClipBinding(
    "c", ClipAnchor.MESSAGE, "m", "a", "p", ClipCapture("t0", "t1", "d"), true, emptyList(),
)

class ClipBindingTest {
    private val small = ClipFacts(640, 360, 1, "H.264", 48, 24, 12)
    private fun rect(id: String, y: Double, from: Double, to: Double, w: Double = 0.15) =
        ClipRegion(id, "rect", listOf(
            RegionSample(0, listOf(from, y, w, 0.2)),
            RegionSample(24, listOf(to, y, w, 0.2)),
        ))
    private val first = rect("x", 0.1, 0.1, 0.3)
    private val second = rect("y", 0.6, 0.3, 0.1)
    private val triangle = ClipRegion("z", "polygon", listOf(
        RegionSample(0, listOf(0.6, 0.1, 0.9, 0.1, 0.8, 0.6)),
        RegionSample(24, listOf(0.6, 0.3, 0.9, 0.3, 0.8, 0.8)),
    ))
    private fun checkRegions(vararg regions: ClipRegion) =
        sampleClip.copy(regions = regions.toList()).problem(small, 48)

    @Test fun threeMovingRegionsAtAllAnchorTypes() {
        val binding = sampleClip.copy(regions = listOf(first, second, triangle))
        for (anchor in ClipAnchor.entries) assertNull(binding.copy(anchor = anchor).problem(small, 48))
        assertEquals(0.2, first.at(12)!!.coords[0], 1e-12)
        assertEquals(0.2, second.at(12)!!.coords[0], 1e-12)
        assertEquals(0.7, triangle.at(12)!!.coords.last(), 1e-12)
        assertNull(first.at(-1))
        assertNull(first.at(25))
    }

    @Test fun strictFrameRangeAndAtLeastTwoRisingSamples() {
        val (a, b) = first.samples
        for (bad in listOf(listOf(a), listOf(a, a), listOf(b, a), listOf(a.copy(frame = -1), b),
            listOf(a, b.copy(frame = 48)))) {
            assertEquals("BIND_CLIP_TIME", checkRegions(first.copy(samples = bad)))
        }
        val clock = FrameClock(small.frameCount, small.fps)
        assertEquals(small.durationMs, clock.durationMs)
        val last = clock.frameAt(clock.durationMs - 1)
        assertEquals(47, last)
        assertNull(checkRegions(first.copy(samples = listOf(a, b, b.copy(frame = last)))))
    }

    @Test fun tinyShapesUseTheSmallSizeAndCheckDiagonalWidth() {
        assertNull(checkRegions(rect("x", 0.1, 0.1, 0.3, 48.0 / 640)))
        assertEquals("BIND_CLIP_REGION_TINY", checkRegions(rect("x", 0.1, 0.1, 0.3, 47.0 / 640)))
        val thin = listOf(0.1, 0.1, 0.9, 0.9, 0.9, 0.91)
        val sliver = triangle.copy(samples = triangle.samples.map { it.copy(coords = thin) })
        assertEquals("BIND_CLIP_REGION_TINY", checkRegions(sliver))
    }

    @Test fun crossingBetweenKeyframesFailsEvenWithSeparateEndpoints() {
        val crossing = rect("a", 0.1, 0.3, 0.1)
        assertEquals("BIND_REGION_OVERLAP", checkRegions(first, crossing))
        assertNull(checkRegions(first, second))
    }

    @Test fun badCoordinatesDuplicateIdsAndMismatchedVerticesFail() {
        assertEquals("BIND_REGION_BOUNDS", checkRegions(rect("a", Double.NaN, 0.0, 0.1)))
        assertEquals("BIND_REGION_BOUNDS", checkRegions(rect("a", 0.9, 0.0, 0.1)))
        assertEquals("BIND_CLIP_REGION", checkRegions(first, first))
        val changed = triangle.samples.last().copy(coords = listOf(0.0, 0.1))
        assertEquals("BIND_CLIP_REGION", checkRegions(triangle.copy(samples = listOf(triangle.samples.first(), changed))))
    }

    @Test fun requiredMetadataAndSmallVariant() {
        assertEquals("BIND_CLIP", sampleClip.copy(poster = "").problem(small, 48))
        assertEquals("BIND_CLIP", sampleClip.copy(id = "../x").problem(small, 48))
        assertEquals("BIND_CLIP_SIZE", sampleClip.problem(small.copy(height = 540), 48))
    }
}
