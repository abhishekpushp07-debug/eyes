package studio.script.compiler

import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.assets.AudioProvenance
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Use
import studio.script.compiler.assets.AudioProvenance.Issue
import studio.script.compiler.report.AudioLedger

class AudioProvenanceTest {
    @get:Rule val temp = TemporaryFolder()
    private val build get() = temp.root.toPath().resolve("build")
    private fun hash(byte: Byte) = MessageDigest.getInstance("SHA-256").digest(byteArrayOf(byte))
        .joinToString("") { "%02x".format(it) }
    private val voice = Asset("v1", Use.VOICE, 1, hash(1))
    private val data = mapOf(
        "source" to "recorded", "performer" to "unit", "seconds" to "1.5", "lufs" to "-19",
        "peak" to "-3", "input_sha256" to hash(0), "output_sha256" to hash(1), "consent" to "ref-1",
    )

    @Test fun recordedNeedsExternalIdOnlyForVoice() {
        for (id in listOf("", "  ", "../file")) {
            assertEquals(Issue.AUDIO_CONSENT_MISSING, AudioProvenance.check(voice, data + ("consent" to id)))
        }
        assertEquals(Issue.AUDIO_CONSENT_MISSING, AudioProvenance.check(voice, data - "consent"))
        assertNull(AudioProvenance.check(voice.copy(use = Use.BED), data - "consent"))
    }

    @Test fun syntheticRequiresExactDeclarationAndAttribution() {
        val synth = data - "consent" + mapOf("source" to "synthetic", "tool" to "t", "model" to "m")
        assertEquals(Issue.AUDIO_IMITATION_REFUSED, AudioProvenance.check(voice, synth))
        assertEquals(Issue.AUDIO_IMITATION_REFUSED, AudioProvenance.check(voice, synth + ("imitates" to "unit")))
        val allowed = synth + ("imitates" to "nobody")
        assertNull(AudioProvenance.check(voice, allowed))
        for (key in listOf("tool", "model")) {
            assertEquals(Issue.AUDIO_SIDECAR_INVALID, AudioProvenance.check(voice, allowed - key))
        }
    }

    @Test fun libraryAndGeneratedSources() {
        val cue = voice.copy(use = Use.CUE)
        val sample = data - "consent" + ("source" to "library")
        assertEquals(Issue.AUDIO_LICENCE_MISSING, AudioProvenance.check(cue, sample))
        assertNull(AudioProvenance.check(cue, sample + ("licence" to "fixture")))
        assertNull(AudioProvenance.check(cue, sample + ("source" to "generated")))
    }

    @Test fun missingOrEditedTakeStopsWholeProjection() {
        val result = AudioLedger.write(build, listOf(voice, voice.copy(id = "v2", sha256 = hash(2)),
            voice.copy(id = "v3"))) { if (it.id == "v3") null else data }
        assertEquals(mapOf("v2" to Issue.ASSET_CHECKSUM_MISMATCH, "v3" to Issue.AUDIO_SIDECAR_MISSING), result.issues)
        assertNull(result.packAssets)
    }

    @Test fun invalidMeasurementsAndReservedKeys() {
        for ((key, value) in mapOf("seconds" to "0", "peak" to "NaN", "lufs" to "Infinity",
            "source" to "unknown", "input_sha256" to "invalid", "unexpected" to "value")) {
            assertEquals(Issue.AUDIO_SIDECAR_INVALID, AudioProvenance.check(voice, data + (key to value)))
        }
        assertEquals(Issue.AUDIO_SIDECAR_INVALID, AudioProvenance.check(voice.copy(id = "consent"), data))
        assertTrue(AudioProvenance.forbiddenKey(sequenceOf("v1", "imitates")))
    }

    @Test fun buildReportKeepsCreditsOutsidePack() {
        val result = AudioLedger.write(build, listOf(voice, voice.copy(id = "b1", use = Use.BED))) {
            data + ("performer" to "=a,\"b\"")
        }
        assertEquals(mapOf("b1" to hash(1), "v1" to hash(1)), result.packAssets)
        assertFalse(AudioProvenance.forbiddenKey(result.packAssets!!.keys.asSequence()))
        val lines = Files.readAllLines(build.resolve("audio-ledger.csv"))
        assertEquals(3, lines.size)
        assertEquals("\"b1\",\"bed\",\"1\",\"1.5\",\"recorded\",\"'=a,\"\"b\"\"\"", lines[1])
        assertFalse(lines.joinToString().contains("ref-1"))
    }
}
