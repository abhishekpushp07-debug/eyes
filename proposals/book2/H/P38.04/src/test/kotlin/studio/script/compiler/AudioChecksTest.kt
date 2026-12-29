package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.assets.AudioChecks
import studio.script.compiler.assets.AudioChecks.Target
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Use

class AudioChecksTest {
    private val asset = Asset("v", Use.VOICE, 1024, "a".repeat(64))
    private val data = mapOf(
        "performer" to "fixture", "source" to "recorded", "consent" to "external",
        "input_sha256" to "b".repeat(64), "output_sha256" to asset.sha256,
        "seconds" to "38.6", "lufs" to "-19", "peak" to "-3",
    )
    private val voice = Target((-19).toBigDecimal(), (-2).toBigDecimal(), 500000)
    private val targets = mapOf(Use.VOICE to voice, Use.CUE to voice.copy(lufs = null, maxBytes = 60000),
        Use.BED to voice.copy(lufs = (-30).toBigDecimal()), Use.TENSION to voice.copy(lufs = (-32).toBigDecimal()))

    private fun check(key: String, value: String) =
        AudioChecks.check(asset, data + (key to value), targets, listOf("0.38"))

    @Test fun rejectFourLuAndHonorExactTolerance() {
        assertEquals("AUDIO_LOUDNESS", check("lufs", "-15"))
        assertEquals("AUDIO_LOUDNESS", check("lufs", "-19.500000000000001"))
        assertNull(check("lufs", "-18.5"))
        assertEquals("AUDIO_PEAK", check("peak", "-2"))
    }

    @Test fun compareMeasuredSecondsWithEveryScriptTag() {
        assertEquals("AUDIO_DURATION_MISMATCH", check("seconds", "41"))
        assertNull(check("seconds", "38.6"))
        assertNull(check("seconds", "37"))
        assertNull(check("seconds", "39"))
        assertEquals("AUDIO_DURATION_MISMATCH", check("seconds", "39.000000000000001"))
        assertEquals("AUDIO_DURATION_MISMATCH", AudioChecks.check(asset, data, targets, listOf("0.38", "1.38")))
        assertNull(AudioChecks.check(asset, data + ("seconds" to "98"), targets, listOf("1.38")))
        assertEquals("AUDIO_NOTE_INVALID", AudioChecks.check(asset, data, targets, listOf("0.60")))
    }

    @Test fun verifyIdentityAndPlainNumbersBeforeUsingMeasurements() {
        assertEquals("ASSET_CHECKSUM_MISMATCH", check("output_sha256", "c".repeat(64)))
        assertEquals("AUDIO_SIDECAR_INVALID", check("seconds", "3.86e1"))
        assertEquals("AUDIO_SIDECAR_INVALID", check("peak", "-3d"))
        assertEquals("AUDIO_TARGET_MISSING", AudioChecks.check(asset, data, emptyMap(), emptyList()))
    }

    @Test fun limitsFollowTheManifestBus() {
        fun issue(use: Use, bytes: Long) = AudioChecks.check(asset.copy(use = use, bytes = bytes), data,
            targets, emptyList())
        assertNull(issue(Use.VOICE, 231600))
        assertEquals("AUDIO_SIZE", issue(Use.VOICE, 231601))
        assertNull(issue(Use.CUE, 60000))
        assertEquals("AUDIO_SIZE", issue(Use.CUE, 60001))
        for (use in listOf(Use.BED, Use.TENSION)) assertEquals("AUDIO_LOUDNESS", issue(use, 1024))
    }

    @Test fun replacementCueUsesAnInclusivePeakWindowAndDecodedDuration() {
        fun issue(peak: String, seconds: String = "0.4", bytes: Long = 60_000) = AudioChecks.check(
            asset.copy(use = Use.CUE, bytes = bytes), data + mapOf("peak" to peak, "seconds" to seconds),
            AudioChecks.intakeTargets(), emptyList(),
        )
        assertNull(issue("-6.25"))
        assertNull(issue("-5.75"))
        assertEquals("AUDIO_PEAK", issue("-6.25001"))
        assertEquals("AUDIO_PEAK", issue("-5.74999"))
        assertEquals("AUDIO_DURATION_MISMATCH", issue("-6", "0.400000001"))
        assertEquals("AUDIO_SIZE", issue("-6", bytes = 60_001))
    }
}
