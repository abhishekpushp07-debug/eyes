package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.Graphemes
import studio.script.model.AttentionMode

/** A draft can be seen in focus or acknowledged and left before its row is revealed. */
internal fun Playback.dismissedDraft(): Int? {
    restoredDraft?.let { return it }
    if (current.draft == null || title.manifest.attention != AttentionMode.FREE) return null
    val seq = watching?.item?.seq ?: return null
    return seq.takeUnless { current.notices.any { notice -> notice.seq == seq } }
}

internal fun Playback.enqueueDraft(
    ctx: Ctx,
    item: Item,
) {
    val beats = title.draft(ctx, item)
    if (beats.isEmpty()) return
    val count = Graphemes.count(beats.first().ghost.text)
    for (beat in beats) {
        queue.add { perform(beat, count, FIRST) }
    }
    queue.add {
        fixed = false
        current = current.copy(draft = null)
    }
}

private fun Playback.perform(
    beat: DraftBeat,
    count: Int,
    index: Int,
) {
    fixed = true
    val phase = beat.ghost.phase
    val moving = phase != DraftPhase.REST
    val duration = pacing.scale(beat.durationMs, current.pace, typing = moving)
    val visible =
        when (phase) {
            DraftPhase.TYPE -> index
            DraftPhase.REST -> count
            DraftPhase.DELETE -> count - index
        }
    current = current.copy(draft = beat.ghost.copy(typedGraphemes = visible))
    if (!moving) {
        waitMs = duration
    } else if (index < count) {
        waitMs = componentDelay(index, count, duration)
        queue.addFirst { perform(beat, count, index.inc()) }
    }
}

private const val FIRST = 0
