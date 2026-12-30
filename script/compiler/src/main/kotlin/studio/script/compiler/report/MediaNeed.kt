package studio.script.compiler.report

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.compiler.film.FILM_TOOL
import studio.script.compiler.film.opens
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.WallSpec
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

/**
 * One entry for every question that is answered with something that moves or can be turned. Films that it opens by their
 * names it needs from wherever they come, also when they hang on a wall that is still to come.
 */
public fun EpisodePack.mediaNeeds(): List<MediaNeed> {
    val rows = mediaRows()
    return interactions.indices.flatMap { index ->
        val named = opened(index).map { MediaNeed(index, film(it), null, beatsOf(it)) }
        named.ifEmpty {
            rows
                .filter { row -> right(index).any(row::isAbout) }
                .map { MediaNeed(index, "$it", pinOf(it), beatsOf(it)) }
        }
    }
}

/** Every film and wall of this episode with the beats that show it, asked about or not. */
public fun EpisodePack.mediaShown(): Map<String, Set<Int>> =
    (
        mediaRows().associate { "$it" to beatsOf(it) } +
            films().films.map { it.id.value }.associate { film(it) to beatsOf(it) }
    ).filterValues { it.isNotEmpty() }

/** As a [MediaRow] of its own would be called. */
private fun film(id: String) = "${MediaKind.FILM.label} $id"

/** The films that a question opens by their names. */
private fun EpisodePack.opened(question: Int): List<String> =
    opens(
        ops.indexOfFirst { it is Op.Ask && it.interaction == question },
    )?.takeIf { it.kind == FILM_TOOL }?.ids.orEmpty()

private fun EpisodePack.right(question: Int): List<OptionDef> =
    interactions[question].options.filter { it.result == ChoiceResult.RIGHT }

private fun EpisodePack.pinOf(row: MediaRow): PinId? =
    when (row.kind) {
        MediaKind.PLACE -> placeEntries()[AssetId(row.item)]?.pin
        MediaKind.MODEL -> modelPins()[row.item]
        MediaKind.FILM, MediaKind.WALL -> null
    }

private fun EpisodePack.beatsOf(row: MediaRow): Set<Int> =
    if (row.kind == MediaKind.WALL) handed { it.id == row.item } else beatsOf(row.item)

/** A film comes with a message that holds it, or with the wall it hangs on. */
private fun EpisodePack.beatsOf(film: String): Set<Int> {
    val said = header.assetRefs.filter { it.id == film }.mapNotNull { it.op }
    val sent = ops.indices.filter { AssetId(film) in ((ops[it] as? Op.Say)?.body as? Body.Media)?.assets.orEmpty() }
    return handed { wall -> wall.feeds.any { feed -> feed.record.films.any { it.film.value == film } } } + said + sent
}

private fun EpisodePack.handed(wall: (WallSpec) -> Boolean): Set<Int> =
    walls()
        .walls
        .filter(wall)
        .map { it.item }
        .filterTo(mutableSetOf()) { it in ops.indices }
