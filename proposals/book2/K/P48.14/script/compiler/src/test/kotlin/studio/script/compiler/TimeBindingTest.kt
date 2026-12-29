package studio.script.compiler

import studio.kernel.AssetId
import studio.script.compiler.bind.TimeBinding.Bound
import studio.script.compiler.bind.TimeBinding.Refused
import studio.script.compiler.bind.TimeForm
import studio.script.compiler.bind.TimeForm.At
import studio.script.compiler.bind.TimeForm.During
import studio.script.compiler.bind.TimeForm.Region
import studio.script.compiler.bind.TimeOption
import studio.script.compiler.bind.bindStripTimes
import studio.script.compiler.bind.bindTimes
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TimeBindingTest {
    private val clip = AssetId("sample")
    private val id = RegionId("side")

    private fun bind(vararg forms: TimeForm) = bindTimes(clip, 500, 25, forms.toList()) { _, _ -> true }

    @Test
    fun threeFormsAndOddRateRounding() {
        val actual = bind(At("12.40", "0.5"), During("12.0", "15.5", "0.5"), Region(id, "12.0", "15.5"))
        val expected = listOf(
            TimeOption.At(Moment(clip, 310), 13),
            TimeOption.During(Stretch(clip, 300, 387), 13),
            TimeOption.Region(clip, id, 300..387),
        )
        assertEquals(Bound(expected), actual)
    }

    @Test
    fun rejectInvalidOrOutsideValuesWithoutClamping() {
        for (time in listOf("-1", "20", "20.001", "NaN", "1e99", "9".repeat(65))) {
            assertEquals(Refused(0, "BIND_TIME_OUTSIDE"), bind(At(time, "0.5")))
        }
        assertEquals(Refused(0, "BIND_TIME_OUTSIDE"), bind(During("1", "20", "1")))
        assertEquals(Refused(0, "BIND_TIME_OUTSIDE"), bind(Region(id, "1", "20")))
    }

    @Test
    fun authoringMinimumPrecedesFrameRounding() {
        val short = Refused(0, "BIND_TIME_TOO_SHORT")
        assertEquals(short, bind(At("1", "0.49999999999999999")))
        assertEquals(short, bind(During("1", "2", "0.49")))
        assertEquals(short, bind(During("1.01", "2", "0.5")))
        assertEquals(short, bind(Region(id, "1.01", "2")))
        assertIs<Bound>(bind(Region(id, "1.01", "2.01")))
    }

    @Test
    fun touchingMomentAndRegionRangesFailOnLaterOption() {
        val conflict = Refused(1, "BIND_TIME_TOUCH")
        assertEquals(conflict, bind(At("1", "0.5"), At("2.04", "0.5")))
        assertIs<Bound>(bind(At("1", "0.5"), At("2.08", "0.5")))
        assertEquals(conflict, bind(Region(id, "1", "2"), Region(id, "2", "3")))
        assertIs<Bound>(bind(Region(id, "1", "2"), Region(RegionId("other"), "2", "3")))
    }

    @Test
    fun stretchNeedsBothOverlappingEndpointRanges() {
        val first = During("1", "4", "0.5")
        assertEquals(Refused(1, "BIND_TIME_TOUCH"), bind(first, During("2.04", "5.04", "0.5")))
        assertIs<Bound>(bind(first, During("2.04", "5.08", "0.5")))
    }

    @Test
    fun missingAnyFrameRefusesTheRegion() {
        for (missing in 25..50) {
            val result = bindTimes(clip, 500, 25, listOf(Region(id, "1", "2"))) { key, frame ->
                key == id && frame != missing
            }
            assertEquals(Refused(0, "BIND_TIME_INVISIBLE"), result)
        }
    }

    @Test
    fun firstAndLastPicturesAreOffLimitsForMoments() {
        for (time in listOf("0", "0.039999999999999999", "19.96", "19.9999")) {
            assertEquals(Refused(0, "BIND_TIME_EDGE"), bind(At(time, "0.5")))
        }
        assertIs<Bound>(bind(At("0.04", "0.5"), At("19.959999999999", "0.5")))
    }

    @Test
    fun lastStillHasAnInclusiveWindowButNoPhantomSuccessor() {
        fun strip(vararg forms: TimeForm) = bindStripTimes(clip, 120, 24, forms.toList()) { _, _ -> true }
        val noStill = Refused(0, "BIND_TIME_NO_STILL")
        assertIs<Bound>(strip(At("0.05", "0.5"), At("4.5", "0.5")))
        assertEquals(noStill, strip(At("4.55", "0.5")))
        assertEquals(noStill, strip(At("4.92", "0.5")))
        assertIs<Bound>(strip(At("4.92", "0.92")))
        assertEquals(Refused(0, "BIND_TIME_EDGE"), strip(At("4.96", "0.5")))
        assertIs<Bound>(strip(During("0", "4.5", "0.5"), Region(id, "3.95", "4.95")))
        assertEquals(Refused(1, "BIND_TIME_NO_STILL"), strip(At("1", "0.5"), During("0", "4.55", "0.5")))
    }

    @Test
    fun partialSecondAndOddFrameRateUseTheActualStrip() {
        val form = At("19.959999999999", "0.5")
        fun strip(count: Int) = bindStripTimes(clip, count, 25, listOf(form)) { _, _ -> false }
        assertIs<Bound>(bind(form))
        assertEquals(Refused(0, "BIND_TIME_NO_STILL"), strip(500))
        assertIs<Bound>(strip(501))
    }
}
