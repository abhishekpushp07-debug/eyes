package studio.script.compiler.resolve

import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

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

            val following = episode.items.subList(index.inc(), episode.items.size).firstOrNull { it !is Item.Note }
            val transcript = (following as? Item.Message)?.let { quote(item, it) }
            if (transcript == null) {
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

            val updated = message.media.map { if (it is Media.Voice) it.copy(transcript = transcript) else it }
            paired[item.ref] = message.copy(media = updated)
            paired.remove(following.ref)
            suppressed.add(following.ref)
        }
        val items = episode.items.filterNot { it.ref in suppressed }
        return Checked(VoicePairingResult(episode.copy(items = items), paired.toMap()), warnings)
    }

    private fun quote(
        voice: Item.Message,
        candidate: Item.Message,
    ): String? {
        if (voice.who != candidate.who || voice.time != candidate.time) return null
        val text = candidate.text.trimEnd()
        return text.removeSurrounding("\"").takeIf { it != text }
    }
}
