package studio.script.compiler.check

import studio.kernel.AssetId

/** Check resolved audio in script order. Only packHeard is input to the pack writer. */
internal object HeardAlone {
    enum class Kind { VOICE, BED, BOUND_CUE, UNBOUND_CUE }
    data class Sound(
        val kind: Kind,
        val heard: String? = null,
        val scriptNote: String? = null,
        val scriptTranscript: String? = null,
    )

    enum class Code { AUDIO_HEARD_UNDECIDED, AUDIO_TRANSCRIPT_MISSING }
    data class Error(val asset: AssetId, val code: Code)
    data class BriefEntry(val asset: AssetId, val scriptNote: String?)
    data class Result(
        val errors: List<Error>,
        val writingBrief: List<BriefEntry>,
        val packHeard: Map<AssetId, String>,
    )

    // Whitespace, controls, combining marks and invisible fillers cannot decide an asset.
    private val visible = Regex("""[\p{L}\p{N}\p{P}\p{S}&&[^\u115f\u1160\u2800\u3164\uffa0]]""")

    fun check(sounds: Map<AssetId, Sound>, release: Boolean): Result {
        val errors = mutableListOf<Error>()
        val brief = mutableListOf<BriefEntry>()
        val pack = mutableMapOf<AssetId, String>()
        for ((id, sound) in sounds) {
            if (sound.kind == Kind.UNBOUND_CUE) continue
            if (sound.kind == Kind.VOICE && !visible.containsMatchIn(sound.scriptTranscript.orEmpty())) {
                errors += Error(id, Code.AUDIO_TRANSCRIPT_MISSING)
            }
            val decision = sound.heard
            if (decision == null || !visible.containsMatchIn(decision)) {
                brief += BriefEntry(id, sound.scriptNote)
                if (release) errors += Error(id, Code.AUDIO_HEARD_UNDECIDED)
            } else if (decision != "atmosphere") {
                pack[id] = decision
            }
        }
        return Result(errors, brief, if (errors.isEmpty()) pack else emptyMap())
    }
}
