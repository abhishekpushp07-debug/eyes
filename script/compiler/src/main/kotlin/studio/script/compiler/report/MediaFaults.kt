package studio.script.compiler.report

import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmTable
import studio.script.model.story.PlaceTable
import studio.script.model.story.StoryTable
import studio.script.model.story.WallTable

/** All that can be wrong with a film, a room or a file. The gate of the season reads these names in small letters. */
internal enum class Wrong {
    TOO_HEAVY,
    NO_PLAIN_FORM,
    ABSENT_FILE,
    IDLE_FILE,
    NOT_ANSWERABLE,
    SAME_LABEL,
    NO_WORDS,
    UNTOLD,
    GIVEN_AWAY,
    PLACEHOLDER,
    NOT_DELIVERED,
    UNREADABLE,
    LEFT_OUT,
    SECOND_LOOK,

    /** It still fits. The only one that holds nobody back. */
    NEARLY_FULL,
}

/** One thing that is wrong: the [sentence] for the writer, who knows the story, and names for everybody else. */
internal data class MediaFault(
    val thing: MediaThing,
    val wrong: Wrong,
    val sentence: String,
    /** What belongs to no episode has none. */
    val episode: Int = 0,
) {
    fun at(pack: EpisodePack): MediaFault = copy(sentence = "${pack.address}: $sentence", episode = pack.header.episode)
}

/** What a fault is about, by its names and as a sentence [called] it. */
internal data class MediaThing(
    val kind: String,
    val id: String,
    val called: String = "$kind $id",
) {
    fun has(
        wrong: Wrong,
        sentence: String,
    ): MediaFault = MediaFault(this, wrong, sentence)

    override fun toString(): String = called
}

internal val MediaRow.thing: MediaThing get() = MediaThing(kind.name.lowercase(), item, "$this")

internal fun film(id: Any): MediaThing = MediaThing("film", "$id")

/** What is written in the tables and does not hold together. The phone would leave it out without a word. */
internal fun EpisodePack.torn(): List<MediaFault> {
    val unread = listOf(FilmTable.TABLE, WallTable.TABLE, PlaceTable.TABLE).filter { it.isTorn(this) }
    return unread.map { table(it).has(Wrong.UNREADABLE, "${it.name} cannot be read") } +
        films().faults().map { table(FilmTable.TABLE).has(Wrong.LEFT_OUT, it) } +
        walls().faults(films()).map { table(WallTable.TABLE).has(Wrong.LEFT_OUT, it) } + tornRooms()
}

private fun table(of: StoryTable<*>) = MediaThing("table", of.name)

private fun StoryTable<*>.isTorn(pack: EpisodePack): Boolean =
    (if (picture) pack.direction else pack.tables)[name] != null && of(pack) == null

private fun EpisodePack.tornRooms(): List<MediaFault> {
    val table = PlaceTable.TABLE.of(this) ?: PlaceTable()
    val rooms = table.places.map { it.place.id.value to it.place.faults() } + table.plans.map { it.id to it.faults() }
    return rooms.flatMap { (id, faults) ->
        faults.map { MediaThing("place", id).has(Wrong.LEFT_OUT, "places.$id left out: $it") }
    }
}

/** The poster stands in the chat before anybody asks. It must not be the very moment that is asked for. */
internal fun EpisodePack.posters(): List<MediaFault> =
    films().films.filter { film -> film.words.seen.any { it.still == film.stills.poster } }.map {
        val sentence =
            "the poster of ${it.id} is also the still of one of its moments, so it gives that moment away. Take another."
        film(it.id).has(Wrong.GIVEN_AWAY, sentence)
    }

internal fun EpisodePack.placeholders(): List<MediaFault> =
    header.assetRefs.filter { header.release && it.placeholder }.map {
        MediaThing(it.kind, it.id).has(Wrong.PLACEHOLDER, "${it.kind} ${it.id} is still a placeholder.")
    }
