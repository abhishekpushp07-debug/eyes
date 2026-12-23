package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.PacingProfile
import studio.script.model.pack.TitlePack

internal class DraftBeat(
    val ghost: DraftGhost,
    val durationMs: Long,
    private val count: Int,
) {
    fun at(elapsedMs: Long): DraftGhost {
        val passed = progress(count, elapsedMs, durationMs)
        val visible =
            when (ghost.phase) {
                DraftPhase.TYPE -> passed
                DraftPhase.REST -> count
                DraftPhase.DELETE -> count - passed
            }
        return ghost.copy(typedGraphemes = visible)
    }
}

/** This is a performance of a compiled event, never a second send opportunity. */
internal fun TitlePack.draft(
    context: Ctx,
    item: Item,
): List<DraftBeat> {
    val event = (item as? Item.Pill)?.event ?: return emptyList()
    if (event.kind != "draft.deleted") return emptyList()
    val text = event.fields["text"] ?: return emptyList()
    val line = playerLine(context, text)
    val empty = DraftGhost(context, text, DraftPhase.TYPE, NONE)
    val full = DraftGhost(context, text, DraftPhase.REST, line.count)
    val deletion = line.durationMs / DELETE_SPEED
    return listOf(
        DraftBeat(empty, line.durationMs, line.count),
        DraftBeat(full, manifest.pacing.draftRestMs, line.count),
        DraftBeat(full.copy(phase = DraftPhase.DELETE), deletion, line.count),
    )
}

internal val PacingProfile.draftRestMs: Long get() = maxReadMs

private const val DELETE_SPEED = 3L
private const val NONE = 0
