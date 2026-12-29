package studio.script.compiler.resolve

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.sem.DayWord
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes

/**
 * Story time runs on. Only a change of phone may set it back, by ten hours at most and only if its note says so, and what
 * came to a phone meanwhile lies in the time before it was taken up.
 */
internal class PhoneClock(
    notes: StoryNotes,
) {
    val problems: MutableList<Problem> = mutableListOf()
    private val turns = notes.notes<StoryNote.Phone>().map { it.note }.associateBy { it.ref }
    private val away = notes.notes<StoryNote.Away>().associateBy { it.note.ref }
    private val ends = notes.notes<StoryNote.AwayEnd>().mapTo(mutableSetOf()) { it.note.ref }
    private var meanwhile: Meanwhile? = null
    private var told = false

    fun sets(ref: SourceRef): Boolean = turns[ref]?.from != null || ref in away || ref in ends

    fun changes(ref: SourceRef): Boolean = ref in turns

    /** Where the clock stands at this line, when [latest] is the latest minute of the road before it. */
    fun start(
        ref: SourceRef,
        latest: StoryInstant,
    ): StoryInstant {
        turns[ref]?.let {
            meanwhile = null
            return taken(it, latest)
        }
        away[ref]?.let { return before(it.note, latest).also { block -> meanwhile = block }.from }
        val back = meanwhile?.taken.takeIf { ref in ends } ?: latest
        if (ref in ends) meanwhile = null
        return back
    }

    /** Whatever stands inside an AWAY block came inside its time, and nothing overtakes the road before it. */
    fun check(
        ref: SourceRef,
        time: StoryInstant,
        floor: Floor?,
    ) {
        told = true
        val block = meanwhile
        if (floor != null && time < floor.at) {
            problem("${time.clock} lies before ${floor.at.clock}. ${floor.words}", ref)
        }
        if (block == null || time in block.from..block.to) return
        problem(
            "${time.clock} lies outside this AWAY block, which runs from ${block.from.clock} to ${block.to.clock}.",
            ref,
        )
    }

    private fun taken(
        note: StoryNote.Phone,
        latest: StoryInstant,
    ): StoryInstant {
        val from = note.from ?: return latest
        val here = StoryInstant(latest.date, from)
        val above = latest.clock
        // The first note of an episode has nothing above it but the date.
        if (!told) return here.also { told = true }
        val before = from.lastBefore(latest)
        val back = latest - before
        val (start, doubt) =
            when (note.day) {
                DayWord.AGAIN -> {
                    before to
                        "$from is far before $above. Ten hours are the most to go back.".takeIf { back > MOST_BACK }
                }

                DayWord.NEXT -> {
                    here + DAY to null
                }

                DayWord.LATER -> {
                    here to "$from is not later than $above above.".takeIf { here <= latest }
                }

                null -> {
                    (if (back == NONE) here else before + DAY) to
                        unsaid(here, latest).takeIf { back in ONE..MOST_BACK }
                }
            }
        doubt?.let { problem(it, note.ref) }
        return start
    }

    /** Far back can only be the next day. Near back could be either, and the wrong one would show the player a wrong date. */
    private fun unsaid(
        here: StoryInstant,
        latest: StoryInstant,
    ): String {
        val word = if (here > latest) "night" else "day"
        val later = if (here > latest) "'later the same day' or " else "or "
        return "${here.clock} lies just before ${latest.clock}. " +
            "End the note with 'the same $word again', $later'the next day'."
    }

    /** Both ends lie before the minute in which the phone is taken up, the night before if need be. */
    private fun before(
        note: StoryNote.Away,
        taken: StoryInstant,
    ): Meanwhile {
        val to = note.to.lastBefore(taken)
        if (to.date != taken.date && taken - to > DAY - MOST_BACK) {
            val message = "This block ends at ${note.to}, after the phone was taken up at ${taken.clock}"
            problem("$message or more than 14 hours before it.", note.ref)
        }
        return Meanwhile(note.from.lastBefore(to), to, taken)
    }

    private fun StoryClock.lastBefore(end: StoryInstant): StoryInstant =
        StoryInstant(end.date, this).let { if (it > end) it + -DAY else it }

    private fun problem(
        message: String,
        ref: SourceRef,
    ) {
        problems.add(Problem(ProblemCode.STORY_PHONE_CLOCK, Severity.ERROR, message, ref))
    }

    /** The minute that the next timed line may not overtake, and why. */
    class Floor(
        val at: StoryInstant,
        val words: String,
    )

    private class Meanwhile(
        val from: StoryInstant,
        val to: StoryInstant,
        val taken: StoryInstant,
    )

    private companion object {
        const val NONE = 0L
        const val ONE = 1L
        const val MOST_BACK = 600L
        const val DAY = 1440L
    }
}
