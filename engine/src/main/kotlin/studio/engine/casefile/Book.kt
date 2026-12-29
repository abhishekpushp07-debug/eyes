package studio.engine.casefile

import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.pack.TitlePack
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

/** All that he has seen so far, evening by evening. [carries] are what the finished ones left him and what tonight began with. */
internal class Book(
    val title: TitlePack,
    val chapters: List<Chapter>,
    private val carries: List<Carry>,
) {
    private val firstDay =
        chapters.firstNotNullOfOrNull { evening -> evening.date?.let { it.epochDay() - evening.episode.dec() } }

    /** Every exhibit in the order in which he received it. That order never changes, also when an old pack is gone. */
    private val exhibits: Map<PinId, Int> =
        carries
            .flatMap { carry ->
                carry.inventory.pins.entries
                    .sortedBy { it.value.grantedSeq }
                    .map { it.key }
            }.plus(chapters.last().rows.mapNotNull { (it.item as? Item.PinDrop)?.pin })
            .distinct()
            .withIndex()
            .associate { it.value to it.index.inc() }

    private val flags = carries.flatMap { it.flags }.toSet() + chapters.last().flags.keys

    fun number(pin: PinId): Int = exhibits.getValue(pin)

    fun numberOrNull(pin: PinId): Int? = exhibits[pin]

    /** The first day of the story is day one. */
    fun day(date: StoryDate): Int = (date.epochDay() - (firstDay ?: date.epochDay())).toInt().coerceAtLeast(NONE).inc()

    /** Where his road came by [mark], or null as long as it has not. */
    fun reached(mark: Mark): Place? =
        when (mark) {
            is Mark.Reached -> {
                val evening = chapters.getOrNull(mark.episode.dec())
                evening?.passed?.get(mark.op)?.let { evening.place(it) }
            }

            is Mark.Holds -> {
                val wanted =
                    mark.flags.terms
                        .filterNot { it.negated }
                        .map { it.flag }
                if (mark.flags.holds(flags)) wanted.map(::since).maxOrNull() ?: START else null
            }
        }

    /** The answer that brought a flag. Where its evening cannot be read any more, the evening itself has to do. */
    private fun since(flag: FlagId): Place {
        for (evening in chapters) evening.flags[flag]?.let { return evening.place(it) }
        return carries
            .indexOfFirst { flag in it.flags }
            .takeIf { it >= NONE }
            ?.let { Place(it.inc(), NONE, null) } ?: START
    }

    fun Chapter.place(row: Int): Place =
        Place(
            episode,
            row,
            rows
                .lastOrNull {
                    it.item.seq <= row &&
                        it.item.storyTime != null
                }?.item
                ?.at,
        )

    private companion object {
        const val NONE = 0
        val START = Place(NONE, NONE, null)
    }
}

private fun StoryDate.epochDay(): Long = LocalDate.of(year, month, day).toEpochDay()
