package studio.sim

import kotlinx.serialization.json.Json
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable

/** What becomes of something that an episode wrote down, once its evening is over. */
public enum class Fate {
    /** A later evening of the round asks for it, or an ending inside the round. */
    READ,

    /** Only an evening after the round does. */
    AFTER,

    /** On every road it is written once more before anybody asks for it, so the first time made no difference. */
    OVERWRITTEN,
    NEVER,
}

public enum class Kept { FLAG, PIN, METER }

/** A place that asks for what an earlier evening wrote down. A table and the end of a season stand on no line. */
public data class Reader(
    val episode: Int,
    val line: Int? = null,
)

/** Something that stays when the evening ends, and where it was written first in this [episode], counted from the first. */
public data class Carried(
    val kind: Kept,
    val name: String,
    val episode: Int,
    val line: Int,
)

/** [readers] come before it is written once more on every road. */
public data class CarriedFate(
    val what: Carried,
    val fate: Fate,
    val readers: List<Reader>,
)

/** A question with several ways on, and the later places that can tell which of them was taken. */
public data class Decision(
    val episode: Int,
    val line: Int,
    val fate: Fate,
    val readers: List<Reader>,
    /** Its own evening asks, further on. */
    val today: Boolean,
)

public data class CarriedOver(
    /** All episodes of the title as a writer calls them, such as `s1.e3`. */
    val names: List<String>,
    val through: Int,
    val decisions: List<Decision>,
    val all: List<CarriedFate>,
) {
    /** No later evening of the round knows which way was taken. Some choices are meant to be small: no mistake. */
    val small: List<Decision> get() = decisions.filter { it.fate != Fate.READ }

    /** No later evening of the whole title does. */
    val forgotten: List<Decision> get() = decisions.filter { it.readers.isEmpty() }
}

/** Reads the packs and plays nothing. The [episodes] are those of the whole title, because the later ones may ask for much. */
internal fun carriedOver(
    title: TitlePack,
    episodes: List<LoweredEpisode>,
    through: Int,
): CarriedOver {
    val phone = Json.encodeToJsonElement(PhoneProfile.serializer(), title.manifest.phone)
    val always = (title.tables - EndingTable.TABLE.name).values.plus(phone).flatMap { it.names() }
    val evenings = episodes.mapIndexed { at, episode -> EveningNotes(at.inc(), episode, always) }
    val season = SeasonNotes(EndingTable.TABLE.of(title), evenings, through)
    val round = evenings.take(through)
    return CarriedOver(
        episodes.map { it.pack.address },
        through,
        round.flatMap { evening -> evening.asked.map { season.decision(evening, it) } },
        round.flatMap { evening -> evening.first().map { season.fate(it) } },
    )
}

/** Where something happens: in which evening, and at which of its operations. */
private data class Place(
    val evening: EveningNotes,
    val pc: Int,
) : Comparable<Place> {
    override fun compareTo(other: Place): Int = compareValuesBy(this, other, { it.evening.number }, { it.pc })

    fun reader() = Reader(evening.number, evening.line(pc))
}

private class SeasonNotes(
    private val ending: EndingTable?,
    private val evenings: List<EveningNotes>,
    private val through: Int,
) {
    fun fate(what: Carried): CarriedFate {
        val season = evenings[what.episode.dec()].header.season
        val later = evenings.drop(what.episode).filter { it.header.season == season }
        val end = end(what.episode).takeIf { ending?.flags.orEmpty().any { it.value == what.name } }
        val asking =
            later.flatMap { evening -> evening.asks(what.name).map { Place(evening, it) } } + listOfNotNull(end)
        val again =
            later
                .flatMap { evening ->
                    evening.notes.filter { it.always && it.what.name == what.name }.map { Place(evening, it.pc) }
                }.minOrNull()
        val hearing = asking.filter { again == null || it <= again }.sorted().map { it.reader() }
        return CarriedFate(what, hearing.fate(lost = asking.isNotEmpty()), hearing.distinct())
    }

    fun decision(
        evening: EveningNotes,
        asked: Asked,
    ): Decision {
        val fates = evening.notes.filter { it.pc == asked.pc && it.what.name in asked.telling }.map { fate(it.what) }
        val chosen =
            end(evening.number).takeIf {
                ending?.chose.orEmpty().any {
                    it.episode == evening.header.episode && it.interaction == asked.interaction
                }
            }
        // A sealed answer is read to him again on the evening on which its envelope is opened.
        val opened =
            evening.opened(asked.interaction).mapNotNull { mark ->
                sameSeason(evening, mark.episode)?.let { Place(it, mark.op) }
            }
        val later = opened.filter { it.evening.number > evening.number } + listOfNotNull(chosen)
        val readers =
            (fates.flatMap { it.readers } + later.map { it.reader() })
                .distinct()
                .sortedWith(compareBy({ it.episode }, { it.line ?: Int.MAX_VALUE }))
        val today =
            asked.telling.flatMap(evening::asks).any { it > asked.pc || it == EveningNotes.BEGINNING } ||
                opened.any { it.evening.number == evening.number }
        val fate = readers.fate(lost = fates.any { it.fate == Fate.OVERWRITTEN })
        return Decision(evening.number, checkNotNull(evening.line(asked.pc)), fate, readers, today)
    }

    /** The end of the season that [episode] belongs to. An ending is told apart by flags or by the answers themselves. */
    private fun end(episode: Int): Place? {
        val last = ending?.after?.let { sameSeason(evenings[episode.dec()], it) }
        return last?.takeIf { it.number >= episode }?.let { Place(it, Int.MAX_VALUE) }
    }

    /** The evening that counts as [number] in the season of [own]. */
    private fun sameSeason(
        own: EveningNotes,
        number: Int,
    ): EveningNotes? = evenings.find { it.header.season == own.header.season && it.header.episode == number }

    private fun List<Reader>.fate(lost: Boolean): Fate =
        when {
            any { it.episode <= through } -> Fate.READ
            isNotEmpty() -> Fate.AFTER
            lost -> Fate.OVERWRITTEN
            else -> Fate.NEVER
        }
}
