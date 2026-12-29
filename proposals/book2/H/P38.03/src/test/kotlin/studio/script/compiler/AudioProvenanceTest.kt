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

    private val sidecar get() = Files.createDirectories(temp.root.toPath().resolve("v1")).resolve("sidecar.json")
    private val intake = """{"input_sha256": "${hash(0)}", "licence": "a, \"b\"", "lufs": "-19.0", """ +
        """"output_sha256": "${hash(1)}", "peak": "-3", "performer": "\u0915\ud83d\ude00", """ +
        """"seconds": "1.500000000", "source": "recorded"}""" + "\n"

    private fun release(proof: AudioProvenance.Declaration? = null, asset: Asset = voice) =
        AudioLedger.writeStaged(build, temp.root.toPath(), listOf(asset),
            if (proof == null) emptyMap() else mapOf(asset.id to proof))

    @Test fun stagedRecordingNeedsConsentBoundToThisTake() {
        val consent = AudioProvenance.Declaration(hash(1), consent = "ref-1")
        assertEquals(Issue.AUDIO_SIDECAR_MISSING, release().issues["v1"])
        Files.writeString(sidecar, intake)
        assertEquals(Issue.AUDIO_CONSENT_MISSING, release().issues["v1"])
        assertNull(release(consent.copy(outputSha256 = hash(2))).packAssets)
        assertEquals(Issue.ASSET_CHECKSUM_MISMATCH, release(consent, voice.copy(sha256 = hash(2))).issues["v1"])
        assertEquals(mapOf("v1" to hash(1)), release(consent).packAssets)
        assertTrue(Files.readString(build.resolve("audio-ledger.csv")).contains("क😀"))
    }

    @Test fun stagedSyntheticVoiceNeedsExplicitOperatorDisclosure() {
        Files.writeString(sidecar, intake.replace("recorded", "synthetic"))
        val proof = AudioProvenance.Declaration(hash(1), tool = "tool", model = "unit", imitates = "nobody")
        assertEquals(Issue.AUDIO_IMITATION_REFUSED, release().issues["v1"])
        assertEquals(Issue.AUDIO_IMITATION_REFUSED, release(proof.copy(imitates = "other")).issues["v1"])
        assertNull(release(proof.copy(model = null)).packAssets)
        assertNull(release(proof.copy(consent = "ref-1")).packAssets)
        assertNotNull(release(proof).packAssets)
    }

    @Test fun malformedOrSelfApprovedStagingCannotPass() {
        val proof = AudioProvenance.Declaration(hash(1), consent = "ref-1")
        for (bad in listOf(intake + "{}", intake.dropLast(2), intake.replace("0915", "09xx"),
            intake.replace("\\ude00", ""), intake.replaceFirst("{", """{"consent": "self", """),
            intake.replaceFirst("{", """{"\u0073ource": "generated", """), intake + " ".repeat(65536))) {
            Files.writeString(sidecar, bad)
            assertEquals(Issue.AUDIO_SIDECAR_INVALID, release(proof).issues["v1"])
        }
    }
}
