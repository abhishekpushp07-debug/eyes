package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.Graphemes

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
