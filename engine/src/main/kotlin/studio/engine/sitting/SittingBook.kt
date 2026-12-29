package studio.engine.sitting

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.session.SessionState
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings

/** The sittings of one pack, and what never changes about them. */
internal class SittingBook(
    val pack: EpisodePack,
) {
    private val sittings =
        Sittings.TABLE
            .of(pack)
            .orEmpty()
            .entries
            .sortedByDescending { it.value.from }
    private val origins by lazy { Origins(pack) }

    /** The sitting that is going on, until something after it is on the screen. */
    fun view(frame: SessionState): SittingView? {
        for ((id, sitting) in sittings) {
            val proceedings = frame.proceedings(sitting, origins) ?: continue
            return if (proceedings.left) null else frame.read(id, sitting, proceedings)
        }
        return null
    }

    private fun SessionState.read(
        id: String,
        sitting: Sitting,
        proceedings: Proceedings,
    ): SittingView {
        val said = recordLines(this, sitting, proceedings)
        val outcome = if (proceedings.over) sitting.outcome(pack.settled(view.raw, sitting.until)) else null
        val custody = sitting.custody
        val record = said.toMutableList()
        custody?.overLine(proceedings.rows, words().text(RecordWords.HOURS_OVER))?.let(record::insert)
        val lines = record.onPaper().addingAll(listOfNotNull(outcome?.let { WrittenPaper.Line(it) }))
        return SittingView(
            id = id,
            name = sitting.name,
            kind = sitting.kind,
            // How the script calls somebody can say who hides behind a number.
            seats = sitting.seats.map { it.copy(names = emptyList()) }.toPersistentList(),
            floor = floor(sitting, proceedings),
            speaker = said.lastOrNull()?.line?.by,
            record =
                WrittenPaper(
                    AssetId("record.$id"),
                    WrittenPaper.Kind.RECORD,
                    sitting.name,
                    view.raw.episode,
                    lines,
                ),
            exhibits = persistentListOf(),
            move = move(sitting),
            custody = custody?.at(view.storyClock),
            outcome = outcome,
        )
    }
}

/** An open question has been reached although it has no row. The machine stands at it and is not ahead of the screen. */
private fun SessionState.floor(
    sitting: Sitting,
    proceedings: Proceedings,
): ContactId? {
    val row = proceedings.rows.mapNotNull { it.origin?.pc }.maxOrNull() ?: return null
    val reached = if (interaction == null) row else maxOf(row, view.raw.cursor.pc)
    return sitting.floors
        .filter { it.from <= reached }
        .maxByOrNull { it.from }
        ?.who
}

private fun SessionState.move(sitting: Sitting): SittingView.Move? {
    val open = interaction?.index ?: return null
    return sitting.moves.firstOrNull { it.ask == open }?.let { SittingView.Move(it.ask, it.kind, it.voices) }
}

private fun Sitting.outcome(flags: Set<FlagId>): String? =
    degrees
        .firstOrNull {
            it.whenever?.holds(flags) ?: true
        }?.words

/** What stood when the sitting closed. An answer given after it cannot turn the outcome, now or when the record is read again. */
private fun EpisodePack.settled(
    world: World,
    until: Int,
): Set<FlagId> {
    val (before, after) = ops.withIndex().partition { it.index < until }

    fun List<IndexedValue<Op>>.flags() =
        mapNotNull { (it.value as? Op.Ask)?.interaction }
            .flatMap { ask ->
                world.pending
                    .attempt(ask)
                    .tried
                    .flatMap { interactions[ask].options[it].flags }
            }.toSet()
    return world.flags - (after.flags() - before.flags())
}
