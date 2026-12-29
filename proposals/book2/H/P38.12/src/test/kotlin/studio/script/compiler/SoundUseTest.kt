package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.assets.AudioChecks.Target
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Use
import studio.script.compiler.report.SoundUse
import studio.script.compiler.report.SoundUse.Binding
import studio.script.compiler.report.SoundUse.Clip
import studio.script.compiler.report.SoundUse.Slot
import studio.script.compiler.report.SoundUse.Source

class SoundUseTest {
    private val sha = "a".repeat(64)
    private val targets = Use.entries.associateWith {
        Target(if (it == Use.CUE) null else (-19).toBigDecimal(), (-2).toBigDecimal(), 9000)
    }
    private val data = mapOf(
        "source" to "recorded", "performer" to "private-token", "consent" to "consent-token",
        "input_sha256" to "b".repeat(64), "output_sha256" to sha,
        "seconds" to "1", "peak" to "-3", "lufs" to "-19",
    )
    private val take = Clip(Asset("v", Use.VOICE, 1000, sha), data, "atmosphere")
    private val cue = Clip(Asset("c", Use.CUE, 1000, sha), data, "atmosphere")
    private val bed = Clip(Asset("b", Use.BED, 1000, sha), data, "atmosphere")
    private val tension = Clip(Asset("t", Use.TENSION, 1000, sha), data, "atmosphere")
    private val voice = Binding("s1", Slot.VOICE_NOTE, "v", "transcript-token", sha, "0.01")

    private fun report(bindings: List<Binding>, title: List<Clip>, defaults: List<Clip> = emptyList()) =
        SoundUse.collect(mapOf(1 to bindings), title, defaults, targets)

    @Test fun allSlotsResolveWithTitlePrecedence() {
        val bindings = listOf(
            voice, Binding("s2", Slot.CUE, "c"), Binding("s3", Slot.TONE, "c"), Binding("s4", Slot.BED, "b"),
            Binding("s5", Slot.TENSION, "t"), Binding("s6", Slot.RINGTONE, "c"), Binding("s7", Slot.STREAM, "c"),
            voice.copy(site = "s8", slot = Slot.VOICE, noteTag = null),
        )
        val episodes = report(bindings.reversed(), listOf(take, cue, tension), listOf(cue.copy(sidecar = null), bed))
        assertEquals(Slot.entries.toSet(), episodes.single().rows.map { it.slot }.toSet())
        val episode = episodes.single()
        assertEquals(1, episode.present)
        assertEquals(0, episode.owed)
        assertEquals(1, episode.defaultBeds)
        assertEquals(0, episode.defaultCues)
        assertTrue(episode.rows.all { it.problems.isEmpty() })
        assertEquals(bindings.map { it.site to it.id }, episode.rows.map { it.site to it.id })
        for (row in episode.rows) {
            assertEquals(if (row.slot == Slot.BED) Source.DEFAULT else Source.TITLE, row.source)
        }
    }

    @Test fun countEachDefaultUseAndListThreeDistinctOwedVoices() {
        val calls = listOf(
            Binding("a", Slot.BED, "b"), Binding("b", Slot.BED, "b"), Binding("c", Slot.TONE, "c"),
            Binding("d", Slot.RINGTONE, "c"), Binding("e", Slot.STREAM, "c"),
        )
        val defaults = listOf(bed, cue, take)
        val owed = listOf(voice, voice.copy(site = "s2", id = "v2"), voice.copy(site = "s3", id = "v3"))
        val episodes = SoundUse.collect(mapOf(3 to owed, 2 to emptyList(), 1 to calls), emptyList(), defaults, targets)
        assertEquals(listOf(1, 2, 3), episodes.map { it.number })
        assertEquals(2, episodes.first().defaultBeds)
        assertEquals(3, episodes.first().defaultCues)
        assertTrue(episodes.first().rows.all { it.problems.isEmpty() })
        assertTrue(episodes[1].rows.isEmpty())
        assertEquals(3, episodes.last().owed)
        assertEquals(owed.map { it.id }, episodes.last().rows.map { it.id })
        assertTrue(episodes.last().rows.all { it.problems == listOf("AUDIO_VOICE_OWED") })
    }

    @Test fun missingEvidenceIsCountedPerAssetAndReportedPerBinding() {
        val missing = voice.copy(transcript = null, markedSha256 = null)
        val clips = listOf(take.copy(sidecar = null, heard = null))
        val episode = report(listOf(missing, missing.copy(site = "s2")), clips).single()
        assertEquals(1, episode.noProvenance)
        assertEquals(1, episode.noDecision)
        assertEquals(1, episode.noMarks)
        for (row in episode.rows) {
            assertEquals(listOf("AUDIO_SIDECAR_MISSING", "AUDIO_TRANSCRIPT_MISSING", "AUDIO_HEARD_UNDECIDED",
                "AUDIO_MARKS_MISSING"), row.problems)
        }
    }

    @Test fun anyReleaseFindingFailsEvenIfOtherUsesPass() {
        val cases = mapOf(
            "AUDIO_CONSENT_MISSING" to (take.copy(sidecar = data - "consent") to voice),
            "AUDIO_IMITATION_REFUSED" to (take.copy(sidecar = data + ("source" to "synthetic")) to voice),
            "ASSET_CHECKSUM_MISMATCH" to (take.copy(sidecar = data + ("output_sha256" to "c".repeat(64))) to voice),
            "AUDIO_PEAK" to (take.copy(sidecar = data + ("peak" to "0")) to voice),
            "AUDIO_TRANSCRIPT_MISSING" to (take to voice.copy(transcript = "\u2800")),
            "AUDIO_HEARD_UNDECIDED" to (take.copy(heard = " ") to voice),
            "AUDIO_MARKS_MISSING" to (take to voice.copy(markedSha256 = "b".repeat(64))),
            "AUDIO_DURATION_MISMATCH" to (take to voice.copy(noteTag = "0.04")),
            "AUDIO_NOTE_INVALID" to (take to voice.copy(noteTag = null)),
        )
        for ((code, pair) in cases) {
            val (clip, note) = pair
            val episodes = report(listOf(Binding("a", Slot.BED, "b"), note), listOf(clip), listOf(bed))
            assertEquals(listOf(code), episodes.single().rows.flatMap { it.problems })
        }
    }

    @Test fun noSilentFallbackOrUnverifiedDefault() {
        val binding = listOf(Binding("a", Slot.CUE, "c"))
        val wrong = bed.copy(asset = bed.asset.copy(id = "c"))
        fun issues(title: List<Clip>, default: Clip) =
            report(binding, title, listOf(default)).single().rows.single().problems
        assertEquals(listOf("AUDIO_USE_MISMATCH"), issues(listOf(wrong), cue))
        val broken = cue.copy(sidecar = null)
        assertEquals(listOf("AUDIO_SIDECAR_MISSING"), issues(listOf(broken), cue))
        assertEquals(listOf("AUDIO_SIDECAR_MISSING"), issues(emptyList(), broken))
        val uses = listOf(Binding("s", Slot.TENSION, "t"))
        val row = report(uses, emptyList(), listOf(tension)).single().rows.single()
        assertEquals(listOf("AUDIO_MISSING"), row.problems)
    }

    @Test fun malformedInputCannotPass() {
        assertThrows(IllegalArgumentException::class.java) { report(listOf(voice), listOf(take, take)) }
        assertThrows(IllegalArgumentException::class.java) { report(listOf(voice.copy(site = "s\n1")), listOf(take)) }
    }
}
