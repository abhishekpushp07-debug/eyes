package studio.script.model

import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind
import java.util.Collections

const val STREAM_APP_KIND = "stream"

// Retain the earlier proposal's import path for downstream readers.
typealias AppId = studio.kernel.AppId

@ConsistentCopyVisibility
data class StreamDef private constructor(val id: String, val app: AppId, val cues: List<StreamCue>) {
    constructor(id: String, app: AppId, cues: Collection<StreamCue>) :
        this(id, app, Collections.unmodifiableList(cues.toList()))

    fun verify(itemCount: Int): String? {
        if (cues.any { it.item !in 0 until itemCount }) return "VERIFY_STREAM_ITEM"
        if (id.isBlank()) return "VERIFY_STREAM_ID"
        if (AppId.of(app.value).getOrNull() == null) return "VERIFY_STREAM_APP"
        if (cues.firstOrNull()?.kind != StreamCueKind.Open || cues.count { it.kind == StreamCueKind.Open } != 1) {
            return "VERIFY_STREAM_OPEN"
        }
        var previous = -1
        var end: Int? = null
        val seen = mutableSetOf<StreamCueKind>()
        for (cue in cues) {
            if ((cue.kind == StreamCueKind.Effect) != (cue.effect != null)) return "VERIFY_STREAM_EFFECT"
            if (cue.item < previous || cue.item == end) return "VERIFY_STREAM_ORDER"
            if (cue.item != previous) seen.clear()
            if (cue.kind != StreamCueKind.Effect && !seen.add(cue.kind)) return "VERIFY_STREAM_DUPLICATE"
            if (cue.kind == StreamCueKind.End) {
                if (end != null) return "VERIFY_STREAM_END"
                end = cue.item
            }
            previous = cue.item
        }
        return null
    }

    /** Project verified definitions against a single path. Keep same-item cues in binding order. */
    fun revealedCues(revealed: Set<Int>): List<StreamCue> {
        val open = cues.firstOrNull() ?: return emptyList()
        if (open.kind != StreamCueKind.Open || open.item !in revealed) return emptyList()
        return buildList {
            for (cue in cues) if (cue.item in revealed) {
                add(cue)
                if (cue.kind == StreamCueKind.End) break
            }
        }
    }
}
