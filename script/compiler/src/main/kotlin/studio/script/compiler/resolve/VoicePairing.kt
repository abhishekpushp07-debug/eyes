package studio.script.compiler.resolve

import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.unquoted

public data class VoicePairingResult(
    val episode: EpisodeAst,
    val media: Map<SourceRef, MediaMessage>,
)

public object VoicePairing {
    public fun pair(
        episode: EpisodeAst,
        media: Map<SourceRef, MediaMessage>,
    ): Checked<VoicePairingResult> {
        val paired = media.toMutableMap()
        val suppressed = mutableSetOf<SourceRef>()
        val warnings = mutableListOf<Problem>()
        for ((index, item) in episode.items.withIndex()) {
            if (item !is Item.Message) continue
            val message = paired[item.ref] ?: continue
            if (message.media.none { it is Media.Voice }) continue

            val pair = transcript(episode, index, item)
            if (pair == null) {
                warnings.add(
                    Problem(
                        ProblemCode.SEMANTIC_VOICE_NO_TRANSCRIPT,
                        Severity.WARNING,
                        "Add a quoted transcript from the same speaker at the same time after this voice note.",
                        item.ref,
                    ),
                )
                continue
            }

            val (ref, text) = pair
            paired[item.ref] = message.withTranscript(text)
            paired.remove(ref)
            suppressed.add(ref)
        }
        val items = episode.items.filterNot { it.ref in suppressed }
        return Checked(VoicePairingResult(episode.copy(items = items), paired.toMap()), warnings)
    }

    private fun MediaMessage.withTranscript(text: String): MediaMessage =
        copy(media = media.map { if (it is Media.Voice) it.copy(transcript = text) else it })

    private fun transcript(
        episode: EpisodeAst,
        index: Int,
        voice: Item.Message,
    ): Pair<SourceRef, String>? {
        val following = episode.items.subList(index.inc(), episode.items.size).firstOrNull { it !is Item.Note }
        val candidate = following as? Item.Message ?: return null
        if (voice.who != candidate.who || voice.time != candidate.time) return null
        return candidate.text
            .trimEnd()
            .unquoted()
            ?.let { candidate.ref to it }
    }
}
