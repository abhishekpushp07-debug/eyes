package studio.surfaces.hearing

import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.sitting.SittingView
import studio.kernel.ContactId
import studio.kernel.Graphemes
import studio.script.model.Cast
import studio.script.model.story.Sitting
import studio.surfaces.clockLabel

/** The page of a sitting. This file is the only one that knows the engine's view. */
internal fun SittingView.sheet(cast: Cast): RecordSheet {
    val notes = asides.map { RecordAside(it.after, it.words) }.toPersistentList()
    return record.sheet(cast).copy(asked = asked?.plus(ONE), asides = notes)
}

/** The record alone, as the clerk has it, in the room and in his files. */
internal fun WrittenPaper.sheet(cast: Cast): RecordSheet {
    val seats = room?.seats.orEmpty()
    val rows =
        lines.mapIndexed { at, line ->
            line.row(at + ONE, seats.firstOrNull { it.who == line.by }, nameOn(line, cast))
        }
    return RecordSheet(title, rows.toPersistentList())
}

/** Whoever has a seat is called here what stands under it, or nothing: the page names nobody whom the room does not know. */
private fun WrittenPaper.nameOn(
    line: WrittenPaper.Line,
    cast: Cast,
): String {
    val who = line.by
    val seated = room?.takeIf { room -> room.seats.any { it.who == who } }
    return (line.called ?: if (seated == null) who?.let(cast::nameOf) else seated.called[who]).orEmpty()
}

/** The room of a sitting. In an interrogation nobody sits at a bench. */
internal fun SittingView.plan(): RoomPlan =
    RoomPlan(
        seats
            .map {
                RoomSeat(it.who.value, called[it.who], it.side, it.who == floor, it.who == speaker)
            }.toPersistentList(),
        across = kind == Sitting.Kind.INTERROGATION,
    )

private fun WrittenPaper.Line.row(
    number: Int,
    seat: Sitting.Seat?,
    who: String,
): RecordRow =
    RecordRow(
        number = number,
        who = who,
        words = text,
        time = at?.clock?.format().orEmpty(),
        stamp = mark.orEmpty(),
        struck = struck,
        ours = seat?.side == Sitting.Side.OURS,
        // Nobody speaks the line of a paper: it is there, and the stamp falls on it.
        spokenMs = if (mark == null) minOf(Graphemes.count(text) * LETTER_MS, LONGEST_MS) else AT_ONCE,
    )

/** As in the chats: a number he does not know stays a number. */
private fun Cast.nameOf(who: ContactId): String {
    val person = contacts.firstOrNull { it.id == who }
    return person.clockLabel(you = person?.name.orEmpty())
}

private const val LETTER_MS = 45L
private const val LONGEST_MS = 1_800L
