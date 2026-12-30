package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.engine.query.shownName
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.matchesSource
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef

/** What this player holds tonight, at the row that [frame] shows. A frame of a run that is over gives an empty file. */
public suspend fun TitleSession.caseFile(frame: SessionState): CaseFile = book(frame)?.caseFile() ?: CaseFile()

internal fun Book.caseFile(): CaseFile {
    val open = openThings()
    return CaseFile(
        people = people(),
        days = days(),
        exhibits = exhibits(),
        proved = proved(),
        open = open,
        sealed = envelopes(),
        suspected = suspicions(),
        scenes = scenes(open),
    )
}

private fun Book.people(): PersistentList<CaseFile.Person> =
    chapters
        .flatMap { it.company() }
        .distinctBy { it.contact }
        .map { CaseFile.Person(it.contact, title.cast.shownName(it.contact).orEmpty(), it.place.at) }
        .toPersistentList()

private class Found(
    val evening: Chapter,
    val row: Int,
    val paper: PinDef,
)

/**
 * Every paper that he holds, once, from the evening on which he received it. After an update the script may hand it to him on
 * another evening, or on two, or hand him one there that he never had.
 */
private fun Book.found(): List<Found> =
    chapters
        .flatMap { evening -> evening.papers.map { (row, paper) -> Found(evening, row, paper) } }
        .filter { !isOver(it.evening) || received(it.paper.id) != null }
        .sortedBy { received(it.paper.id) != it.evening.number }
        .distinctBy { it.paper.id }

private fun Book.exhibits(): PersistentList<CaseFile.Exhibit> =
    found()
        .mapNotNull { exhibit(it.evening, it.row, it.paper) }
        .sortedBy { it.number }
        .toPersistentList()

private fun Book.exhibit(
    evening: Chapter,
    seq: Int,
    paper: PinDef,
): CaseFile.Exhibit? {
    val found = evening.rows.first { it.item.seq == seq }
    val origin = evening.origin(found, paper)
    return CaseFile.Exhibit(
        number = number(paper.id) ?: return null,
        pin = paper.id,
        title = paper.title,
        words = paper.description,
        from = origin?.let { title.cast.writer(it) },
        episode = evening.number,
        at = found.item.at,
        thread = origin?.chat,
        row = origin?.takeIf { it.chat != null }?.item?.seq,
        app = (found.context as? OpContext.InApp)?.id,
    )
}

/** The message that holds it, or else the last one that somebody sent here. Nobody gives him what he finds in a room. */
private fun Chapter.origin(
    found: Row,
    paper: PinDef,
): Row? {
    val source =
        view.raw.inventory.pins[paper.id]
            ?.source
    val message =
        rows.firstOrNull { row ->
            row.chat?.let { (row.item as? Item.Bubble)?.matchesSource(it, source) } == true
        }
    val before =
        rows
            .takeWhile {
                it !== found
            }.filter { it.context == found.context && it.context != OpContext.InScene }
    return message ?: before.lastOrNull { view.raw.cast.writer(it) != null }
}

private val Row.chat: ThreadId? get() = (context as? OpContext.InThread)?.id

/** Under the name that his phone shows. What he sent himself came from nobody. */
private fun Cast.writer(row: Row): String? {
    val item = row.item
    if (item is Item.Bubble) {
        return shownName(item.from).takeIf { contacts.none { it.id == item.from && it.kind == ContactKind.ME } }
    }
    val who = (item as? Item.Pill)?.event?.fields?.get("who") ?: return null
    return contacts.firstOrNull { it.name == who || who in it.aliases }?.let { shownName(it.id) } ?: who
}

/** The [first] message between him and somebody on that day, his own or theirs. */
internal class Met(
    val contact: ContactId,
    val first: Item.Bubble,
    val place: Place,
    val date: StoryDate,
)

/** Whoever wrote to him, and whom he answered with nobody else there. */
internal fun Chapter.company(): List<Met> {
    val cast = view.raw.cast
    val others =
        cast.contacts
            .filterNot { it.kind == ContactKind.ME || it.kind == ContactKind.SYSTEM }
            .map { it.id }
    return rows.mapNotNull { row ->
        val bubble = row.item as? Item.Bubble ?: return@mapNotNull null
        val spoken =
            cast.threads
                .firstOrNull { it.id == row.chat }
                ?.members
                .orEmpty() - view.raw.player
        val contact = if (bubble.from == view.raw.player) spoken.singleOrNull() else bubble.from
        val place = place(bubble.seq)
        contact?.takeIf { it in others }?.let { Met(it, bubble, place, date(place)) }
    }
}

/** What held, once the listener has said so. What did not hold is not here, and nothing says that it was tried. */
private fun Book.proved(): PersistentList<CaseFile.Fact> =
    chapters
        .flatMap { it.answers }
        .filter { it.holds }
        .map { CaseFile.Fact(it.answer, numbers(it)) }
        .toPersistentList()

private class Happened(
    val place: Place,
    val date: StoryDate,
    val moment: CaseFile.Moment,
)

private fun Book.days(): PersistentList<CaseFile.Day> {
    val happened = (found().map { it.told() } + chapters.flatMap { it.given() } + opened()).sortedBy { it.place }
    val byDay = happened.groupBy { it.date }
    val company = chapters.flatMap { it.company() }.groupBy({ it.date }, { it.contact })
    return (byDay.keys + company.keys)
        .sortedBy { it.epochDay() }
        .map { date ->
            val people = company[date].orEmpty().distinct().toPersistentList()
            CaseFile.Day(day(date), date, byDay[date].orEmpty().picked().toPersistentList(), people)
        }.toPersistentList()
}

/** A full day keeps what weighs most, and of equal things the first. So more of the same never pushes out what he reads. */
private fun List<Happened>.picked(): List<CaseFile.Moment> =
    sortedWith(compareBy({ -weight.indexOf(it.moment.kind) }, { it.place }))
        .take(MOST)
        .sortedBy { it.place }
        .map { it.moment }

private val weight =
    listOf(MomentKind.FOUND, MomentKind.PROVED, MomentKind.DECIDED, MomentKind.SEALED, MomentKind.OPENED)

private fun Found.told(): Happened = evening.happened(MomentKind.FOUND, paper.title, evening.place(row))

private fun Chapter.given(): List<Happened> =
    answers.mapNotNull {
        when {
            it.seal != null -> happened(MomentKind.SEALED, it.answer.asked, place(it.from))
            !it.proves -> happened(MomentKind.DECIDED, it.answer.said, place(it.from))
            it.holds -> happened(MomentKind.PROVED, it.answer.said, place(it.from))
            else -> null
        }
    }

private fun Book.opened(): List<Happened> =
    sealed().mapNotNull { envelope ->
        val evening = chapters.firstOrNull { it.number == envelope.opened?.episode } ?: return@mapNotNull null
        envelope.opened?.let { evening.happened(MomentKind.OPENED, envelope.given.answer.said, it) }
    }

private fun Chapter.happened(
    kind: MomentKind,
    words: String,
    place: Place,
) = Happened(place, date(place), CaseFile.Moment(kind, words, place.at))

private const val MOST = 6
