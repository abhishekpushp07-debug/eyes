package studio.engine.vm

import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TimeTargetsTest {
    private val clip = AssetId("sample")
    private val other = AssetId("other")
    private val region = RegionId("side")
    private val moment = Moment(clip, 120)
    private val stretch = Stretch(clip, 120, 240)
    private val hit = RegionAt(clip, 120, region)

    @Test
    fun momentIncludesBothEdgesAndMissesOneFrameBeyond() {
        for (frame in 107..133) {
            assertEquals(frame in 108..132, moment.accepts(Moment(clip, frame), 12, 480), "frame $frame")
        }
    }

    @Test
    fun momentToleranceIsOnlyOnTheDeclaration() {
        val adjacent = moment.copy(frame = 121)
        assertNotEquals(moment, adjacent)
        assertTrue(moment.accepts(adjacent, 1, 480))
        assertFalse(adjacent.accepts(moment, 0, 480))
        assertFalse(moment.accepts(moment.copy(clip = other), 12, 480))
        assertFalse(moment.accepts(hit, 12, 480))
        assertFalse(moment.accepts(Target.Hotspot(clip, region.value), 12, 480))
    }

    @Test
    fun invalidAndExtremeFramesAreNeverRoundedOrWrapped() {
        val first = Moment(clip, 0)
        val last = Moment(clip, Int.MAX_VALUE - 1)
        assertTrue(first.accepts(last, Int.MAX_VALUE, Int.MAX_VALUE))
        assertFalse(first.accepts(first, -1, 1))
        assertFalse(first.accepts(first, 0, 0))
        assertFalse(first.accepts(first.copy(frame = Int.MIN_VALUE), 5, 480))
        assertFalse(first.copy(frame = -1).accepts(first, 5, 480))
        assertFalse(last.accepts(last.copy(frame = Int.MAX_VALUE), 3, Int.MAX_VALUE))
    }

    @Test
    fun stretchChecksBothEndsIndependently() {
        for (start in 107..133) {
            for (end in 227..253) {
                val expected = start in 108..132 && end in 228..252
                assertEquals(expected, stretch.accepts(Stretch(clip, start, end), 12, 480), "$start..$end")
            }
        }
    }

    @Test
    fun containingTwoExtraSecondsAtEachEndIsNotAMatch() {
        for (fps in listOf(24, 25, 30)) {
            val declared = Stretch(clip, 5 * fps, 10 * fps)
            val enclosing = Stretch(clip, 3 * fps, 12 * fps)
            assertFalse(declared.accepts(enclosing, (fps + 1) / 2, 20 * fps))
        }
    }

    @Test
    fun malformedAndUnrelatedStretchesFailEvenWithWideTolerance() {
        val reversed = Stretch(clip, 240, 120)
        assertFalse(stretch.accepts(reversed, 480, 480))
        assertFalse(reversed.accepts(stretch, 480, 480))
        assertFalse(stretch.accepts(stretch.copy(from = -1), 480, 480))
        assertFalse(stretch.accepts(stretch.copy(to = 480), 480, 480))
        assertFalse(stretch.accepts(stretch.copy(clip = other), 480, 480))
        assertFalse(stretch.accepts(moment, 480, 480))
        assertFalse(stretch.accepts(stretch, -1, 480))
    }

    @Test
    fun regionIncludesBothEdgesOfItsOwnSpan() {
        for (frame in 119..241) {
            val answer = hit.copy(frame = frame)
            assertEquals(frame in 120..240, acceptsRegionAt(clip, region, 120..240, answer, 480), "frame $frame")
        }
    }

    @Test
    fun regionRequiresTheExactNameAndClipAtThatFrame() {
        assertFalse(acceptsRegionAt(clip, region, 120..240, hit.copy(region = RegionId("SIDE")), 480))
        assertFalse(acceptsRegionAt(clip, region, 120..240, hit.copy(clip = other), 480))
        assertFalse(acceptsRegionAt(clip, region, 120..240, moment, 480))
        assertFalse(acceptsRegionAt(clip, region, 120..240, Target.Hotspot(clip, region.value), 480))
    }

    @Test
    fun malformedRegionDeclarationsFailClosed() {
        for (span in listOf(-1..240, 120..480, 240..120)) {
            assertFalse(acceptsRegionAt(clip, region, span, hit, 480))
        }
        val blank = RegionId(" ")
        assertFalse(acceptsRegionAt(clip, blank, 120..240, hit.copy(region = blank), 480))
    }
}
