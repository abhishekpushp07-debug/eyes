package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.script.compiler.book.BookFact
import studio.script.compiler.book.TimelineBook
import studio.script.compiler.lower.player
import studio.script.model.ir.FileOrigin
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId

/**
 * Somebody at a minute, and at a place when the fact names one. [words] are the writer's own, on the line [ref].
 * [stand] is what vouches for it: the line that opens the scene, or the line of the book.
 */
@Suppress("LongParameterList")
internal class Presence(
    val fact: LaneFact,
    val spot: Spot?,
    val ref: SourceRef,
    val words: String,
    val stand: SourceRef = ref,
    val stated: BookFact? = null,
)

/** Everybody's line from the script alone, with what the book states beside it. Only the writer ever sees it. */
internal class PeopleLines(
    input: SeasonInput,
    private val book: TimelineBook?,
) {
    private val cast = input.source.cast.contacts
    private val things = book?.lanes.orEmpty().associateBy { it.id }
    private val chapters = input.episodes.map { SceneScript(input.tree, it) }

    val origins: List<FileOrigin> = chapters.map { it.origin }
    val play = OnePlay(chapters.map { it.pack }, input.source.player)
    val all: List<Presence> = script(input.source.player) + stated()

    fun name(lane: LaneId): String = cast.find { it.id.value == lane.value }?.name ?: things[lane]?.name ?: lane.value

    /** Where it is told, by its place among the episodes. Less than zero: in another season. */
    fun episode(one: Presence): Int =
        one.spot?.episode ?: one.stated?.let { origins.indexOf(it.found.home.origin) } ?: NOWHERE

    /** Whether the script goes from the scene of one straight to the scene of the other. */
    fun nextScene(
        a: Presence,
        b: Presence,
    ): Boolean {
        if (a.spot == null || a.spot.episode != b.spot?.episode) return false
        val scenes = chapters[a.spot.episode].scenes
        return listOf(a.stand, b.stand).map(scenes::indexOf).sorted().let { (one, other) -> one.inc() == other }
    }

    private fun script(player: ContactId): List<Presence> {
        val others = cast.filter { it.id != player }
        val names = others.flatMap { contact -> (contact.aliases + contact.name).map { it to contact.id } }.toMap()
        return chapters.flatMapIndexed { index, chapter -> SceneWalk(index, chapter, Voices(names), player).read() }
    }

    private fun stated(): List<Presence> =
        book?.facts.orEmpty().map { stated ->
            val (_, home, words) = stated.found
            val chapter = origins.indexOf(home.origin)
            val pc = home.line?.let { line -> chapters.getOrNull(chapter)?.first(line) }
            val fact = checkNotNull(book).truth(stated.fact)
            Presence(fact, pc?.let { Spot(chapter, it) }, stated.ref, words, stated = stated)
        }

    private companion object {
        const val NOWHERE = -1
    }
}

/** `Kit: "..."` at the beginning of a beat or of a sentence. `Kit on the tape: "..."` is not a voice in the room. */
internal class Voices(
    private val names: Map<String, ContactId>,
) {
    private val spoken =
        Regex(
            """(?:^|[.!?…] )(${names.keys.sortedByDescending { it.length }.joinToString(
                "|",
                transform = Regex::escape,
            )}): "[^"]*"""",
        )

    fun of(beats: List<String>): List<Pair<ContactId, String>> =
        beats.flatMap(spoken::findAll).map { names.getValue(it.groupValues.last()) to it.value.trimStart(*STOPS) }

    private companion object {
        val STOPS = charArrayOf('.', '!', '?', '…', ' ')
    }
}
