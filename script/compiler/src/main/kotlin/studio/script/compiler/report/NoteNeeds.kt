package studio.script.compiler.report

import kotlinx.serialization.json.JsonArray
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.Way
import studio.script.model.ir.RealtimeSpan
import studio.script.model.story.LockTable
import kotlin.reflect.KClass

private const val HAND = "hand"

/** What the notes of the writer in one episode ask for, and which block of its binding file answers each. */
internal class NoteNeeds(
    private val episode: SeasonEpisode,
) {
    private val overrides = episode.bindings.overrides

    /** The locks of this chapter in their order. Each asks for its code here, so none meets a note of another chapter. */
    private val locks: List<SourceRef> =
        overrides.file
            ?.story
            ?.let { story ->
                val key = LockTable.TABLE.name
                val rows = (story.source.data[key] as? JsonArray).orEmpty().indices
                rows.map { SourceRef(story.file, story.source.line("$key[$it]")) }
            }.orEmpty()

    /** What opens in this chapter by its notes. Two locked things want two locks. */
    private val locked =
        episode.story
            .notes<StoryNote.Locked>()
            .map { it.note }
            .filterNot(::opensLater)
            .map { it.id }
            .distinct()

    /** Null for a note that asks for nothing. */
    fun ability(note: StoryNote): Pair<NeedKind, String>? =
        when (note) {
            is StoryNote.How -> way(note.way)
            is StoryNote.Locked -> NeedKind.NOTE to if (opensLater(note)) "locked.later" else "locked"
            else -> notes[note::class]
        }

    /** The block that answers [note], which stands at [place]. */
    fun block(
        note: StoryNote,
        place: SourceRef,
    ): SourceRef? =
        when (note) {
            is StoryNote.How -> overrides.says(place) ?: stage(place, HAND)
            is StoryNote.RealTime -> stage(place, RealtimeSpan.FIELD)
            is StoryNote.Locked -> lock(note)
            is StoryNote.Media -> overrides.shown(place)
            else -> overrides.choices[place]?.block?.ref ?: overrides.picture(place)
        }

    fun bound(
        note: StoryNote,
        place: SourceRef,
    ): Boolean {
        val question = overrides.choices[place]
        return when (note) {
            is StoryNote.Media -> overrides.shown(place) != null
            is StoryNote.How -> question?.let { meets(it, note.way) } ?: placed(note.way, place)
            is StoryNote.RealTime -> stage(place, RealtimeSpan.FIELD) != null
            is StoryNote.Locked -> lock(note) != null
            else -> question?.says(note) ?: false
        }
    }

    private fun InteractionBinding.says(note: StoryNote) =
        when (note) {
            is StoryNote.Hint -> hints.size >= note.step
            is StoryNote.Fuse -> block["deadline"] != null
            is StoryNote.NoAnswer -> onTimeout != null
            else -> false
        }

    private fun lock(note: StoryNote.Locked): SourceRef? = locks.getOrNull(locked.indexOf(note.id))

    private fun opensLater(note: StoryNote.Locked) = (note.chapter ?: episode.number) > episode.number

    /** A `[[stage]]` that says [key] of the line itself: his hand on the button of a call, or a stretch in real time. */
    private fun stage(
        place: SourceRef,
        key: String,
    ): SourceRef? =
        overrides.stage[place]
            ?.block
            ?.takeIf { key in it.data }
            ?.ref

    /** A call that the player places is no question. His hand stands in a `[[stage]]`. */
    private fun placed(
        way: Way,
        place: SourceRef,
    ) = way == Way.Call && stage(place, HAND) != null

    private fun meets(
        question: InteractionBinding,
        way: Way,
    ): Boolean =
        when (way) {
            is Way.Search -> question.block["tool"] == "search"

            // Without what it opens the phone has no film to show, and the answers stand there as a list.
            is Way.Film -> question.block["tool"] == "film" && question.block["artifact"] != null

            is Way.Thing -> question.options.values.any { row -> row.targets.any { it.startsWith("hotspot") } }

            else -> question.options.values.any { row -> row.targets.isNotEmpty() }
        }

    private fun way(way: Way): Pair<NeedKind, String> =
        when (way) {
            is Way.Film -> {
                NeedKind.FILM to "answer"
            }

            is Way.Thing -> {
                NeedKind.NOTE to "how.object"
            }

            is Way.Search -> {
                NeedKind.NOTE to
                    if (way.within == null && way.finds == null) "how.search" else "how.search.exact"
            }

            Way.Call -> {
                NeedKind.NOTE to "how.call"
            }

            Way.PhoneOrFace -> {
                NeedKind.NOTE to "how.channel"
            }

            Way.Other -> {
                NeedKind.NOTE to "how"
            }
        }

    private companion object {
        /** THEN is for a person and AWAY END closes another note, so they ask for nothing. */
        val notes: Map<KClass<out StoryNote>, Pair<NeedKind, String>> =
            mapOf(
                StoryNote.Phone::class to (NeedKind.PHONE to "change"),
                StoryNote.Away::class to (NeedKind.PHONE to "away"),
                StoryNote.Same::class to (NeedKind.PHONE to "same"),
                StoryNote.Seen::class to (NeedKind.NOTE to "seen"),
                StoryNote.RealTime::class to (NeedKind.NOTE to "realtime"),
                StoryNote.Draft::class to (NeedKind.NOTE to "draft"),
                StoryNote.Fuse::class to (NeedKind.NOTE to "fuse"),
                StoryNote.NoAnswer::class to (NeedKind.NOTE to "silence"),
                StoryNote.Media::class to (NeedKind.NOTE to "media"),
                StoryNote.Hint::class to (NeedKind.NOTE to "hint"),
                StoryNote.Ticks::class to (NeedKind.NOTE to "ticks"),
            )
    }
}

/** The block that says how the thing at [item] plays. A question without targets has only a name for its tool. */
internal fun Overrides.says(item: SourceRef): SourceRef? {
    val question = choices[item]?.takeIf { it.options.values.any { row -> row.targets.isNotEmpty() } }
    return question?.block?.ref ?: picture(item)
}

internal fun Overrides.pointsNowhere(question: SourceRef): Boolean = question in choices && says(question) == null

internal fun Overrides.picture(item: SourceRef): SourceRef? =
    (pins[item]?.block ?: art[item]?.block ?: models[item]?.block)?.ref

/** The block that brings a picture to [item]. A `[[pin]]` shows the one of the message it comes from, and its `card` nobody. */
private fun Overrides.shown(item: SourceRef): SourceRef? {
    val pin = pins[item]?.takeIf { it.source != null || it.model != null }
    return (pin?.block ?: art[item]?.block ?: models[item]?.block)?.ref
}
