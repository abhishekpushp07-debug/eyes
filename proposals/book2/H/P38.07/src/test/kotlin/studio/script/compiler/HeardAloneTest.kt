package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.check.HeardAlone
import studio.script.compiler.check.HeardAlone.BriefEntry
import studio.script.compiler.check.HeardAlone.Code
import studio.script.compiler.check.HeardAlone.Error
import studio.script.compiler.check.HeardAlone.Kind
import studio.script.compiler.check.HeardAlone.Sound

class HeardAloneTest {
    private val note = AssetId("note")
    private val bed = AssetId("bed")
    private val cue = AssetId("cue")
    private val prompt = "SOURCE_ONLY_01"
    private val voice = Sound(Kind.VOICE, scriptNote = prompt, scriptTranscript = "TRANSCRIPT_01")

    @Test fun undecidedVoiceFailsReleaseAndThePromptStaysInTheBrief() {
        val result = HeardAlone.check(mapOf(note to voice), release = true)
        assertEquals(listOf(Error(note, Code.AUDIO_HEARD_UNDECIDED)), result.errors)
        assertEquals(listOf(BriefEntry(note, prompt)), result.writingBrief)
        assertTrue(result.packHeard.isEmpty())
    }

    @Test fun onlyTheWriterDecisionCanReachTheSoundCaption() {
        for (heard in listOf("atmosphere", "  LABEL_01  ")) {
            val result = HeardAlone.check(mapOf(note to voice.copy(heard = heard)), release = true)
            assertTrue(result.errors.isEmpty())
            assertTrue(result.writingBrief.isEmpty())
            assertEquals(if (heard == "atmosphere") emptyMap() else mapOf(note to heard), result.packHeard)
        }
    }

    @Test fun developmentListsAllMissingDecisionsInOrderAndPacksOnlyResolvedDescriptions() {
        val sounds = linkedMapOf(
            bed to Sound(Kind.BED, heard = " \u200b\u2800\u00a0", scriptNote = "SOURCE_ONLY_02"),
            note to voice.copy(heard = "LABEL_01"),
            cue to Sound(Kind.BOUND_CUE),
            AssetId("unused") to Sound(Kind.UNBOUND_CUE),
        )
        val dev = HeardAlone.check(sounds, release = false)
        assertTrue(dev.errors.isEmpty())
        assertEquals(listOf(BriefEntry(bed, "SOURCE_ONLY_02"), BriefEntry(cue, null)), dev.writingBrief)
        assertEquals(mapOf(note to "LABEL_01"), dev.packHeard)
        val release = HeardAlone.check(sounds, release = true)
        assertEquals(dev.writingBrief, release.writingBrief)
        assertEquals(listOf(bed, cue).map { Error(it, Code.AUDIO_HEARD_UNDECIDED) }, release.errors)
        assertTrue(release.packHeard.isEmpty())
    }

    @Test fun decidingTheBackgroundCannotReplaceAScriptTranscript() {
        for (transcript in listOf(null, "", "\t\u2060\ufeff")) {
            val sound = voice.copy(heard = "LABEL_01", scriptTranscript = transcript)
            val result = HeardAlone.check(mapOf(note to sound), release = true)
            assertEquals(listOf(Error(note, Code.AUDIO_TRANSCRIPT_MISSING)), result.errors)
            assertTrue(result.writingBrief.isEmpty())
            assertTrue(result.packHeard.isEmpty())
        }
    }
}
