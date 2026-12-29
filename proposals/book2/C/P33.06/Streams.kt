package studio.script.model

import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind
import java.util.Collections

const val STREAM_APP_KIND = "stream"

// Local stand-in for the existing studio.kernel.AppId in this isolated proposal.
@JvmInline
value class AppId(val value: String)

@ConsistentCopyVisibility
data class StreamDef private constructor(val id: String, val app: AppId, val cues: List<StreamCue>) {
    constructor(id: String, app: AppId, cues: Collection<StreamCue>) :
        this(id, app, Collections.unmodifiableList(cues.toList()))

    fun verify(itemCount: Int): String? {
        if (cues.any { it.item !in 0 until itemCount }) return "VERIFY_STREAM_ITEM"
        if (cues.firstOrNull()?.kind != StreamCueKind.Open || cues.count { it.kind == StreamCueKind.Open } != 1) {
            return "VERIFY_STREAM_OPEN"
        }
        if (cues.any { (it.kind == StreamCueKind.Effect) != (it.effect != null) }) return "VERIFY_STREAM_EFFECT"
        return null
    }

    /** Project verified definitions against a single path. Keep same-item cues in binding order. */
    fun revealedCues(revealed: Set<Int>): List<StreamCue> {
        val open = cues.firstOrNull() ?: return emptyList()
        if (open.kind != StreamCueKind.Open || open.item !in revealed) return emptyList()
        return cues.filter { it.item in revealed }
    }
}
