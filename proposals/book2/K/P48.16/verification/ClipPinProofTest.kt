package verification

import studio.apps.evidence.clip.ClipPin
import studio.engine.vm.accepts
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.script.model.ir.Moment
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Verification only. The app supplies exact values. P48.13 remains the only matcher.
class ClipPinProofTest {
    private val id = AssetId("sample")
    private val clip = ClipRef(id, false, false, 150, 24)
    private val stills = intArrayOf(0, 24, 48, 72, 96, 120, 144)

    private fun selected(value: Target): Target =
        checkNotNull(checkNotNull(ClipPin.create(clip, value, stills)).selection)

    @Test fun momentChecksActualFrameEvenWhenTilesLookTheSame() {
        val expected = selected(Moment(id, 51)) as Moment
        assertTrue(expected.accepts(selected(Moment(id, 63)), 12, clip.frameCount))
        assertFalse(expected.accepts(selected(Moment(id, 64)), 12, clip.frameCount))
    }

    @Test fun stretchChecksBothEndsAndNeverMatchesAMoment() {
        val expected = selected(Stretch(id, 30, 90)) as Stretch
        assertTrue(expected.accepts(selected(Stretch(id, 18, 102)), 12, clip.frameCount))
        assertFalse(expected.accepts(selected(Stretch(id, 17, 102)), 12, clip.frameCount))
        assertFalse(expected.accepts(selected(Stretch(id, 18, 103)), 12, clip.frameCount))
        assertFalse(expected.accepts(selected(Moment(id, 30)), 12, clip.frameCount))
    }
}
