package studio.surfaces.hearing

import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.sitting.SittingView
import studio.kernel.ContactId
import studio.kernel.Graphemes
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.story.Sitting
import studio.surfaces.clockLabel

/** The page of a sitting. This file is the only one that knows the engine's view. */
internal fun SittingView.sheet(cast: Cast): RecordSheet {
    val ours = seats.filter { it.side == Sitting.Side.OURS }.map { it.who }
    val rows = record.lines.mapIndexed { at, line -> line.row(at + ONE, cast, line.by in ours) }
    return RecordSheet(name, rows.toPersistentList(), asked(cast))
}

/** Somebody whose name is still a secret has none on the line. Then it is the other side's if a number has a seat there. */
private fun SittingView.asked(cast: Cast): Int? {
    val against = seats.filter { it.side == Sitting.Side.THEIRS || it.side == Sitting.Side.WITNESS }.map { it.who }
    val hidden = cast.contacts.any { it.kind == ContactKind.UNKNOWN_NUMBER && it.id in against }
    val at =
        record.lines.indexOfLast { line ->
            line.mark == null && (line.by in against || (hidden && line.by == null && line.called != null))
        }
    return if (at < NONE) null else at + ONE
}

/** The room of a sitting. In an interrogation nobody sits at a bench. */
internal fun SittingView.plan(cast: Cast): RoomPlan =
    RoomPlan(
        seats
            .map {
                RoomSeat(it.who.value, cast.nameOf(it.who), it.side, it.who == floor, it.who == speaker)
            }.toPersistentList(),
        across = kind == Sitting.Kind.INTERROGATION,
    )

private fun WrittenPaper.Line.row(
    number: Int,
    cast: Cast,
    ours: Boolean,
): RecordRow =
    RecordRow(
        number = number,
        who = called ?: by?.let(cast::nameOf).orEmpty(),
        words = text,
        time = at?.clock?.format().orEmpty(),
        stamp = mark.orEmpty(),
        struck = struck,
        ours = ours,
        // Nobody speaks the line of a paper: it is there, and the stamp falls on it.
        spokenMs = if (mark == null) minOf(Graphemes.count(text) * LETTER_MS, LONGEST_MS) else AT_ONCE,
    )

/** As in the chats: a number he does not know stays a number. */
internal fun Cast.nameOf(who: ContactId): String {
    val person = contacts.firstOrNull { it.id == who }
    return person.clockLabel(you = person?.name.orEmpty())
}

private const val LETTER_MS = 45L
private const val LONGEST_MS = 1_800L
