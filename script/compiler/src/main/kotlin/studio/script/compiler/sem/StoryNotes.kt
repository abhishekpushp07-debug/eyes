package studio.script.compiler.sem

import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.BuilderNote
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.nearestKey

/**
 * A note where it stands. [item] is what it speaks of: the item below, for SEEN the message above.
 * [lines] is the stretch a PHONE or AWAY covers, else its own line. [words] stay with the author, never in a pack.
 */
public data class Placed<out N : StoryNote>(
    val note: N,
    val words: String,
    val item: SourceRef?,
    val lines: IntRange,
)

/** Every readable note of one episode, in script order, and what is wrong with the others. */
public data class StoryNotes(
    val placed: List<Placed<StoryNote>> = emptyList(),
    val problems: List<Problem> = emptyList(),
) {
    public inline fun <reified N : StoryNote> notes(): List<Placed<N>> =
        placed.mapNotNull { row -> (row.note as? N)?.let { Placed(it, row.words, row.item, row.lines) } }

    /** The phone in the player's hand at this line. One inside an IF ends with it and gives the one before back. */
    public fun phoneAt(line: Int): Placed<StoryNote.Phone>? = notes<StoryNote.Phone>().lastOrNull { line in it.lines }

    public companion object {
        public fun read(
            episode: EpisodeAst,
            bound: List<BuilderNote>,
            cast: Cast,
            phones: List<String> = emptyList(),
        ): StoryNotes = NotePlacer(episode, bound, cast, phones).place()
    }
}

private class NotePlacer(
    private val episode: EpisodeAst,
    private val bound: List<BuilderNote>,
    private val cast: Cast,
    private val phones: List<String>,
) {
    private val readings = bound.associate { it.ref to NoteReader.read(it.text, it.ref) }
    private val items = episode.items.associateBy { it.ref }
    private val problems = readings.values.mapNotNull { it.problem }.toMutableList()
    private val lastLine =
        episode.items
            .lastOrNull()
            .let { (it as? Item.Choice)?.options?.lastOrNull()?.ref ?: it?.ref }
            ?.line

    fun place(): StoryNotes {
        val placed =
            bound.mapNotNull { row ->
                val reading = readings.getValue(row.ref)
                val note = reading.note ?: return@mapNotNull null
                val item = if (note is StoryNote.Seen) above(row.ref) else row.target
                Placed(note, reading.words, item, lines(note))
            }
        placed.forEach(::check)
        val notes = StoryNotes(placed)
        checkAway(notes)
        checkSilence(notes)
        return notes.copy(problems = problems.sortedBy { it.ref?.line })
    }

    private fun above(ref: SourceRef): SourceRef? =
        episode.items
            .takeWhile { it.ref != ref }
            .lastOrNull { it !is Item.Note }
            ?.ref

    private fun lines(note: StoryNote): IntRange {
        val start = note.ref.line
        return when (note) {
            is StoryNote.Phone -> {
                val next = stop(note.ref) { it is StoryNote.Phone }
                start..(next?.line?.dec() ?: lastLine ?: start)
            }

            is StoryNote.Away -> {
                val end = stop(note.ref) { it is StoryNote.AwayEnd || it is StoryNote.Away || it is StoryNote.Phone }
                start..(end?.takeIf { readings[it]?.note is StoryNote.AwayEnd }?.line ?: start)
            }

            else -> {
                start..start
            }
        }
    }

    /** A stretch stops at such a note, or where the IF it began in ends. What another IF holds is passed over. */
    private fun stop(
        from: SourceRef,
        ends: (StoryNote) -> Boolean,
    ): SourceRef? {
        var inside = false
        for (item in episode.items.dropWhile { it.ref != from }.drop(ITSELF)) {
            if (item is Item.BranchClose && !inside) return item.ref
            if (item is Item.BranchOpen || item is Item.BranchClose) inside = item is Item.BranchOpen
            if (!inside && readings[item.ref]?.note?.let(ends) == true) return item.ref
        }
        return null
    }

    private fun check(row: Placed<StoryNote>) {
        val item = items[row.item]
        val note = row.note
        val message =
            when (note) {
                is StoryNote.Phone -> {
                    listOfNotNull(note.who, note.holder).firstNotNullOfOrNull { comma(it) }
                        ?: unknown(note.who, phones) ?: note.holder?.let { unknown(it) }
                }

                is StoryNote.Same -> {
                    "Put SAME right above its message.".takeIf { item !is Item.Message }
                }

                is StoryNote.Seen -> {
                    "Put SEEN right under the message that was read.".takeIf { item !is Item.Message }
                }

                is StoryNote.Fuse, is StoryNote.NoAnswer, is StoryNote.Hint -> {
                    "Put this note right above its question.".takeIf { item !is Item.Choice }
                }

                else -> {
                    null
                }
            }
        message?.let { problems.add(noteProblem(it, note.ref)) }
    }

    private fun unknown(
        who: String,
        others: Collection<String> = emptyList(),
    ): String? {
        if (cast.resolve(who) != null || who in others) return null
        // ME is whoever holds the phone, so that name helps nobody here.
        val people = cast.contacts.filter { it.kind != ContactKind.ME }.ifEmpty { cast.contacts }
        val near = nearestKey(who, others + people.flatMap { it.aliases + it.name })
        return "Nobody in the cast is called '$who'. Did you mean '$near'?"
    }

    /** "Kit from 09:20" is Kit, and what follows the name would be lost with a name that is only near to it. */
    private fun comma(who: String): String? {
        if (cast.resolve(who) != null || who in phones) return null
        val name =
            (phones + cast.contacts.flatMap { it.aliases + it.name })
                .filter { who.startsWith(it) && rest.matchesAt(who, it.length) }
                .maxByOrNull { it.length } ?: return null
        return "Put a comma after '$name' and nothing else, as in '# PHONE: Kit, held by Ash, from 09:20'."
    }

    private fun checkAway(notes: StoryNotes) {
        val (open, closed) = notes.notes<StoryNote.Away>().partition { it.lines.first == it.lines.last }
        val ends = closed.map { it.lines.last }
        open.mapTo(problems) {
            val message = "Close this stretch with '# AWAY END' on the same phone. All of it stands"
            noteProblem("$message under its '# PHONE:' note.", it.note.ref)
        }
        val phones = notes.notes<StoryNote.Phone>().map { it.lines }
        closed.filter { block -> phones.isNotEmpty() && phones.none { block.lines.first in it } }.mapTo(problems) {
            noteProblem(HIGHER, it.note.ref)
        }
        notes.notes<StoryNote.AwayEnd>().filterNot { it.note.ref.line in ends }.mapTo(problems) {
            noteProblem("There is no '# AWAY:' above this AWAY END.", it.note.ref)
        }
    }

    private fun checkSilence(notes: StoryNotes) {
        val answers = notes.notes<StoryNote.NoAnswer>().filter { items[it.item] is Item.Choice }.associateBy { it.item }
        for (fuse in notes.notes<StoryNote.Fuse>()) {
            if (items[fuse.item] is Item.Choice && fuse.item !in answers) {
                problems.add(noteProblem("Say what silence means with '# IF NO ANSWER: 1'.", fuse.note.ref))
            }
        }
        for ((question, row) in answers) {
            val count = (items[question] as? Item.Choice)?.options?.size ?: continue
            if (row.note.answer > count) {
                problems.add(noteProblem("This question has only $count answers.", row.note.ref))
            }
        }
    }

    private companion object {
        const val ITSELF = 1

        /** What belongs to the note and follows a name of it without a comma. */
        val rest = Regex(""" *(?:[;(:]|(?:from|at|held by)\b|\d{1,2}[:.]\d\d)""", RegexOption.IGNORE_CASE)
    }
}

/** Said of a block by whoever reads it first. */
internal const val HIGHER = "Put the AWAY block right under its '# PHONE:' note, above every line of this phone."
