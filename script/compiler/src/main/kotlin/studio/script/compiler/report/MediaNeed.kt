package studio.script.compiler.report

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.placeEntries

/**
 * What somebody must have in hand before [question] is asked: the pin that holds it, or one of the [beats] that show it.
 * With neither, an earlier episode has shown it (see [mediaShown]), or nobody has.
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

/** Every film and wall of this episode with the beats that show it, asked about or not. */
public fun EpisodePack.mediaShown(): Map<String, Set<Int>> =
    mediaRows().associate { "$it" to beatsOf(it) }.filterValues { it.isNotEmpty() }

private fun EpisodePack.right(question: Int): List<OptionDef> =
    interactions[question].options.filter { it.result == ChoiceResult.RIGHT }

private fun EpisodePack.pinOf(row: MediaRow): PinId? =
    when (row.kind) {
        MediaKind.PLACE -> placeEntries()[AssetId(row.item)]?.pin
        MediaKind.MODEL -> modelPins()[row.item]
        MediaKind.FILM, MediaKind.WALL -> null
    }

private fun EpisodePack.beatsOf(row: MediaRow): Set<Int> {
    val handed = walls().walls.filter { it.id == row.item }.map { it.item }
    val said = header.assetRefs.filter { it.id == row.item }.mapNotNull { it.op }
    val sent = ops.indices.filter { AssetId(row.item) in ((ops[it] as? Op.Say)?.body as? Body.Media)?.assets.orEmpty() }
    return (said + sent + handed).filterTo(mutableSetOf()) { it in ops.indices }
}
