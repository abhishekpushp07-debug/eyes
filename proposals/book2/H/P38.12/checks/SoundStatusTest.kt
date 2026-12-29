package studio.script.cli

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.assets.AudioChecks.Target
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Use
import studio.script.compiler.report.SoundUse
import studio.script.compiler.report.SoundUse.Binding
import studio.script.compiler.report.SoundUse.Clip
import studio.script.compiler.report.SoundUse.Slot

/** Isolated cross-module check with the draft compiler and CLI in the same harness. */
class SoundStatusTest {
    private val sha = "a".repeat(64)
    private val data = mapOf(
        "source" to "recorded", "performer" to "private-token", "consent" to "consent-token",
        "input_sha256" to sha, "output_sha256" to sha, "seconds" to "1", "peak" to "-3", "lufs" to "-19",
    )
    private val voice = Binding("s1", Slot.VOICE_NOTE, "v", "transcript-token", sha, "0.01")
    private val bed = Binding("s2", Slot.BED, "b")
    private val take = Clip(Asset("v", Use.VOICE, 1000, sha), data, "atmosphere")
    private val default = Clip(Asset("b", Use.BED, 1000, sha), data, "atmosphere")
    private val release = arrayOf("sound", "status", "--release")
    private val output = StringBuilder()

    private fun episodes(title: List<Clip>) = SoundUse.collect(
        mapOf(1 to listOf(voice, bed)), title, listOf(default),
        Use.entries.associateWith { Target((-19).toBigDecimal(), (-2).toBigDecimal(), 9000) },
    )

    @Test fun allowedDefaultAndVoicePassWithoutLeakingMetadata() {
        assertEquals(0, SoundStatus.run(release, episodes(listOf(take)), output))
        assertTrue(output.contains("1\t1\t0\t1\t0\t0\t0\t0\n"))
        assertTrue(output.contains("use\t1\ts1\tVOICE_NOTE\tv\tTITLE\n"))
        assertTrue(output.contains("use\t1\ts2\tBED\tb\tDEFAULT\n"))
        assertFalse(output.contains("token"))
        assertFalse(output.contains(sha))
    }

    @Test fun oneFixPerProblemAndReleaseFails() {
        val report = episodes(listOf(take.copy(sidecar = data - "consent", heard = null)))
        assertEquals(1, SoundStatus.run(release, report, output))
        val dev = StringBuilder()
        assertEquals(0, SoundStatus.run(arrayOf("sound", "status"), report, dev))
        assertEquals(output.toString(), dev.toString())
        val issues = output.lines().filter { it.startsWith("problem") }.map { it.split('\t') }
        assertEquals(listOf("AUDIO_CONSENT_MISSING", "AUDIO_HEARD_UNDECIDED"), issues.map { it[5] })
        assertTrue(issues.all { it.size == 7 && it.last().isNotBlank() })
        assertFalse(output.contains("token"))
        assertEquals(1, SoundStatus.run(release, episodes(emptyList()), output))
        assertTrue(output.contains("problem\t1\ts1\tVOICE_NOTE\tv\tAUDIO_VOICE_OWED\tSupply"))
    }

    @Test fun malformedCommandAndFailedOutputCannotPass() {
        val report = episodes(listOf(take))
        assertEquals(2, SoundStatus.run(release + "--release", report, output))
        assertEquals(1, SoundStatus.run(release, emptyList(), output))
        val broken = object : Appendable by StringBuilder() {
            override fun append(csq: CharSequence?): Appendable = throw IOException()
        }
        assertEquals(1, SoundStatus.run(release, report, broken))
    }
}
