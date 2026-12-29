package studio.engine.casefile

import studio.engine.director.RevealedWorld
import studio.engine.session.History
import studio.engine.session.SessionState
import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.storyTime
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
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

/** One evening, and of tonight only what he has read. */
internal class Chapter(
    val title: TitlePack,
    val view: RevealedWorld,
) {
    val number: Int = view.raw.episode.episode
    val pack: EpisodePack = checkNotNull(view.pack)

    /** What came before the first evening has no number, and it is not his. */
    val rows: List<Row> by lazy {
        val chats =
            view.raw.threads.keys
                .map { OpContext.InThread(it) }
        (chats + view.raw.timelines.keys)
            .distinct()
            .flatMap { place -> view.items(place).filter { it.seq > NONE }.map { Row(place, it) } }
            .sortedBy { it.item.seq }
    }

    /** The names of the seals, by the question they lie on. */
    val seals: Map<Int, String> =
        CaseTable.TABLE
            .of(pack)
            ?.seals
            .orEmpty()
            .associate { it.interaction to it.id }

    val answers: List<Given> by lazy { Answers(this).read() }

    /** What his answers have brought. The flag of the last one waits until his own words are on the screen. */
    val flags: Set<FlagId> by lazy {
        view.raw.flags.filterTo(mutableSetOf()) { flag ->
            view.revealed == view.raw.seq || view.setAt(flag)?.let { it < view.revealed } == true
        }
    }

    fun place(row: Int): Place {
        val timed = rows.lastOrNull { it.item.seq <= row && it.item.storyTime != null }
        return Place(number, row, timed?.item?.at)
    }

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
    evenings: List<RevealedWorld>,
    private val carries: List<Carry>,
    private val firstDay: StoryDate?,
) {
    val chapters: List<Chapter> = evenings.map { Chapter(title, it) }

    /** Every exhibit in the order in which he received it. */
    private val exhibits: Map<PinId, Int> =
        (carries.map { it.inventory } + chapters.takeLast(ONE).map { it.view.raw.inventory })
            .flatMap { held ->
                held.pins.entries
                    .sortedBy { it.value.grantedSeq }
                    .map { it.key }
            }.distinct()
            .withIndex()
            .associate { it.value to it.index.inc() }

    private val flags = carries.flatMap { it.flags }.toSet() + chapters.lastOrNull()?.flags.orEmpty()

    fun number(pin: PinId): Int? = exhibits[pin]

    /** The first day of the story is day one. Without its date no day has a number, for a wrong one would move later. */
    fun day(date: StoryDate): Int? =
        firstDay?.let { (date.epochDay() - it.epochDay()).toInt().coerceAtLeast(NONE).inc() }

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
        const val ONE = 1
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
    val past = episodes(next, season).filter { it.raw.result.tells(season.results[it.raw.episode.episode.dec()]) }
    val carries = season.results.take(next.episode.dec()).map { it.carry }
    val firstDay = if (next.episode == FIRST) frame.view.episodeDate else firstDay()
    return Book(title, if (over) past else past + frame.view, carries, firstDay)
}

/** Attempts know an option only by its number. What it left behind shows that the script still means the same by it. */
internal fun EpisodeResult?.tells(old: EpisodeResult): Boolean =
    this != null && attempts == old.attempts && flags == old.flags

private const val FIRST = 1

private fun StoryDate.epochDay(): Long = LocalDate.of(year, month, day).toEpochDay()
