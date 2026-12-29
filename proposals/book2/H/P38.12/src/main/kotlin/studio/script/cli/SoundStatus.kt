package studio.script.cli

import java.io.IOException
import studio.script.compiler.report.SoundUse.Episode

internal object SoundStatus {
    private fun fix(code: String) = when (code) {
        "AUDIO_MISSING" -> "Supply a matching file or bind an allowed studio default"
        "AUDIO_VOICE_OWED" -> "Supply and bind the approved voice take"
        "AUDIO_USE_MISMATCH" -> "Bind an asset of the required kind"
        "AUDIO_TRANSCRIPT_MISSING" -> "Bind the writer's transcript"
        "AUDIO_HEARD_UNDECIDED" -> "Request a sound description or atmosphere decision from the writer"
        "AUDIO_MARKS_MISSING" -> "Validate all line marks against the current take"
        "AUDIO_CONSENT_MISSING" -> "Supply the signed consent reference for this take"
        "AUDIO_IMITATION_REFUSED" -> "Use a non-imitating voice and record its declaration"
        "AUDIO_LICENCE_MISSING" -> "Record the library licence"
        "AUDIO_SIDECAR_MISSING", "AUDIO_SIDECAR_INVALID", "ASSET_CHECKSUM_MISMATCH" ->
            "Repeat intake and verify the sidecar, declarations and checksum"
        "AUDIO_LOUDNESS", "AUDIO_PEAK", "AUDIO_SIZE" -> "Repeat intake within the audio limits"
        "AUDIO_TARGET_MISSING", "AUDIO_TARGET_INVALID" -> "Correct the intake targets for this use"
        "AUDIO_NOTE_INVALID", "AUDIO_DURATION_MISMATCH" -> "Check the note duration against the script tag"
        else -> "Resolve the compiler diagnostic and rerun sound status"
    }

    fun run(args: Array<String>, episodes: List<Episode>, output: Appendable): Int {
        return try {
            val release = when (args.toList()) {
                listOf("sound", "status") -> false
                listOf("sound", "status", "--release") -> true
                else -> {
                    output.appendLine("Usage: studioc sound status [--release]")
                    return 2
                }
            }
            if (episodes.isEmpty()) return 1
            var failed = false
            output.appendLine("episode\tpresent\towed\tdefaultBeds\tdefaultCues\tnoProvenance\tnoDecision\tnoMarks")
            for (episode in episodes) with(episode) {
                output.appendLine("$number\t$present\t$owed\t$defaultBeds\t$defaultCues\t" +
                    "$noProvenance\t$noDecision\t$noMarks")
                for (row in rows) {
                    val at = "$number\t${row.site}\t${row.slot}\t${row.id}"
                    output.appendLine("use\t$at\t${row.source}")
                    for (code in row.problems) {
                        output.appendLine("problem\t$at\t$code\t${fix(code)}")
                        failed = true
                    }
                }
            }
            if (release && failed) 1 else 0
        } catch (_: IOException) {
            1
        }
    }
}
