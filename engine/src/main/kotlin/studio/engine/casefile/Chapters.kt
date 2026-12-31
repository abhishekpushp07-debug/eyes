package studio.engine.casefile

import studio.engine.director.RevealedWorld
import studio.engine.query.CaseFile
import studio.engine.session.History
import studio.engine.session.SessionState
import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.storyTime
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.pack.TitlePack
import studio.script.model.story.Mark
import studio.script.model.story.Threads
import java.time.LocalDate

/** A point on his own road. */
internal data class Place(
    val episode: Int,
    val row: Int,
    val at: StoryInstant?,
) : Comparable<Place> {
    override fun compareTo(other: Place): Int = compareValuesBy(this, other, Place::episode, Place::row)
}

internal data class Row(
    val context: Ctx,
    val item: Item,
)

/**
 * One evening, and of tonight only what he has read. A finished evening gives up its [pack] and stays in memory, so all
 * that the case file wants of the script is taken out of it here.
 */
internal class Chapter(
    title: TitlePack,
    val view: RevealedWorld,
    pack: EpisodePack = checkNotNull(view.pack),
) {
    val number: Int = pack.header.episode
    val date: StoryDate = pack.header.date

    /** What came before the first evening has no number, and it is not his. */
    val rows: List<Row> =
        (
            view.raw.threads.keys
                .map { OpContext.InThread(it) } + view.raw.timelines.keys
        ).distinct()
            .flatMap { place -> view.items(place).filter { it.seq > NONE }.map { Row(place, it) } }
            .sortedBy { it.item.seq }

    private val clock = rows.map { it.item }.filter { it.storyTime != null }

    /** Every paper that he has received, by its row. */
    val papers: Map<Int, PinDef> =
        rows
            .mapNotNull { row ->
                val pin = (row.item as? Item.PinDrop)?.pin
                pack.pins.firstOrNull { it.id == pin }?.let { row.item.seq to it }
            }.toMap()

    private val asked = Answers(title, pack, view, rows)

    val answers: List<Given> = asked.read()

    /** What he was asked and has passed by, as long as he can still answer it. */
    val lying: List<CaseFile.Question> = asked.lying().map { (question, row) -> question.copy(since = place(row).at) }

    /** Whom he suspected when it closed. */
    val named: Named? = asked.named()

    /** The messages that said tonight who it was, by their rows. */
    val told: Map<Int, ContactId> = view.told(pack)

    /** The part of the promises that belongs to this evening. */
    val promises: List<Threads.Promise> =
        Threads.TABLE
            .of(pack)
            ?.all
            .orEmpty()

    /** What his answers have brought. The flag of the last one waits until his own words are on the screen. */
    val flags: Set<FlagId> =
        view.raw.flags.filterTo(mutableSetOf()) { flag ->
            view.revealed == view.raw.seq || view.setAt(flag)?.let { it < view.revealed } == true
        }

    fun place(row: Int): Place {
        val next = clock.binarySearchBy(row) { it.seq }.let { if (it < NONE) it.inv() else it.inc() }
        return Place(number, row, clock.getOrNull(next.dec())?.at)
    }

    /** Until the first time stands on the screen, it is the day of the title page. */
    fun date(place: Place): StoryDate = place.at?.date ?: date

    private companion object {
        const val NONE = 0
    }
}

/**
 * The season as a book: every evening that can still be read, and tonight as far as he has read it. [carries] are what the
 * finished evenings left him. They come from the save, so a pack that is gone leaves a hole and moves nothing.
 */
internal class Book(
    val title: TitlePack,
    val chapters: List<Chapter>,
    private val carries: List<Carry>,
    private val firstDay: StoryDate?,
) {
    /** Every exhibit in the order in which he received it. */
    private val exhibits: Map<PinId, Int> =
        (
            carries.map { it.inventory } +
                listOfNotNull(
                    chapters
                        .lastOrNull()
                        ?.view
                        ?.raw
                        ?.inventory,
                )
        ).flatMap { held ->
            held.pins.entries
                .sortedBy { it.value.grantedSeq }
                .map { it.key }
        }.distinct()
            .withIndex()
            .associate { it.value to it.index.inc() }

    private val flags = carries.flatMap { it.flags }.toSet() + chapters.lastOrNull()?.flags.orEmpty()

    fun number(pin: PinId): Int? = exhibits[pin]

    fun isOver(evening: Chapter): Boolean = evening.number <= carries.size

    /** The evening on which he received a paper, as the save has it. Null for one that came tonight, or never. */
    fun received(pin: PinId): Int? = carries.indexOfFirst { pin in it.inventory.pins }.inc().takeIf { it > NONE }

    /**
     * The first day of the story is day one. Without its date no day has a number, for a wrong one would move later, and
     * neither has a day before it.
     */
    fun day(date: StoryDate): Int? =
        firstDay?.let { (date.epochDay() - it.epochDay()).toInt().takeIf { days -> days >= NONE }?.inc() }

    /** Whether every evening from this one on can still be read. */
    fun isWhole(from: Int): Boolean {
        val first = from.coerceAtLeast(FIRST)
        val last = maxOf(carries.size, chapters.lastOrNull()?.number ?: NONE)
        return chapters.count { it.number >= first } == (first..last).count()
    }

    /** Where his road came by [mark], or null as long as it has not. */
    fun reached(mark: Mark): Place? =
        when (mark) {
            is Mark.Reached -> {
                val evening = chapters.firstOrNull { it.number == mark.episode }
                evening?.view?.playedAt(mark.op)?.let(evening::place)
            }

            is Mark.Holds -> {
                val wanted =
                    mark.flags.terms
                        .filterNot { it.negated }
                        .map { it.flag }
                if (mark.flags.holds(flags)) wanted.map(::since).maxOrNull() ?: START else null
            }
        }

    /** The answer that brought a flag, or at least the evening, when the answer itself cannot be read any more. */
    private fun since(flag: FlagId): Place {
        val evening = chapters.firstOrNull { flag in it.flags } ?: return START
        val row = evening.view.setAt(flag) ?: NONE
        return if (row > NONE) evening.place(row.inc()) else Place(evening.number.dec(), NONE, null)
    }

    private companion object {
        const val NONE = 0
        val START = Place(NONE, NONE, null)
    }
}

/** A finished evening is in the save, and then it is read from there. Behind the title page nothing of tonight has come yet. */
internal suspend fun History.book(
    frame: SessionState,
    season: SeasonState,
): Book {
    val key = frame.episode
    val over = season.results.size >= key.episode && (frame.view.ended || frame.director.gate != null)
    val next = if (over) key.copy(episode = key.episode.inc()) else key
    val past = chapters(next, season)
    val carries = season.results.take(next.episode.dec()).map { it.carry }
    val firstDay = if (next.episode == FIRST) frame.view.episodeDate else firstDay()
    return Book(title, if (over) past else past + Chapter(title, frame.view), carries, firstDay)
}

private const val FIRST = 1

internal fun StoryDate.epochDay(): Long = LocalDate.of(year, month, day).toEpochDay()
