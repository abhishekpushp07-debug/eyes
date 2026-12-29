package studio.script.compiler.report

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.story.WallTable
import studio.script.model.story.placeEntries
import studio.script.model.story.tables

/**
 * What somebody must have in hand before [question] is asked: the pin that holds it, or one of the [beats] that show it.
 * With neither, an earlier episode has shown it, or nobody has.
 */
public class MediaNeed(
    public val question: Int,
    public val item: String,
    public val pin: PinId?,
    public val beats: Set<Int>,
)

/** One entry for every question that is answered with something that moves or can be turned. */
public fun EpisodePack.mediaNeeds(): List<MediaNeed> =
    mediaRows().flatMap { row ->
        row.questions
            .filter { index -> right(index).any(row::isAbout) }
            .map { MediaNeed(it, "$row", pinOf(row), beatsOf(row)) }
    }

private fun EpisodePack.right(question: Int): List<OptionDef> =
    interactions[question].options.filter { it.result == ChoiceResult.RIGHT }

private fun EpisodePack.pinOf(row: MediaRow): PinId? =
    when (row.kind) {
        MediaKind.PLACE -> placeEntries().getOrNull()?.get(AssetId(row.item))?.pin
        MediaKind.MODEL -> modelPins()[row.item]
        MediaKind.FILM, MediaKind.WALL -> null
    }

private fun EpisodePack.beatsOf(row: MediaRow): Set<Int> {
    val walls = WallTable.read(tables[WallTable.NAME]).getOrNull() ?: WallTable()
    val handed = walls.walls.filter { it.id == row.item }.map { it.item }
    val said = header.assetRefs.filter { it.id == row.item }.mapNotNull { it.op }
    return (said + handed).filterTo(mutableSetOf()) { it in ops.indices }
}
