package studio.script.compiler.resolve

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.sem.Placed
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes

/**
 * Story time runs on. Only a change of phone may set it back, inside one day and only if its note says so, and what came
 * to a phone meanwhile lies in the time before it was taken up.
 */
internal class PhoneClock(
    notes: StoryNotes,
) {
    val problems: MutableList<Problem> = mutableListOf()
    private val phones = notes.notes<StoryNote.Phone>().filter { it.note.from != null }.associateBy { it.note.ref }
    private val away = notes.notes<StoryNote.Away>().associateBy { it.note.ref }
    private val ends = notes.notes<StoryNote.AwayEnd>().mapTo(mutableSetOf()) { it.note.ref }
    private var meanwhile: Meanwhile? = null

    fun sets(ref: SourceRef): Boolean = ref in phones || ref in away || ref in ends

    /** Where the clock stands at this line, when [latest] is the latest minute of the road before it. */
    fun start(
        ref: SourceRef,
        latest: StoryInstant,
    ): StoryInstant {
        phones[ref]?.let {
            meanwhile = null
            return taken(it, latest)
        }
        away[ref]?.let { return before(it.note, latest).also { block -> meanwhile = block }.from }
        val back = meanwhile?.taken.takeIf { ref in ends } ?: latest
        if (ref in ends) meanwhile = null
        return back
    }

    /** Whatever stands inside an AWAY block came inside its time. */
    fun check(
        ref: SourceRef,
        time: StoryInstant,
    ) {
        val block = meanwhile ?: return
        if (time in block.from..block.to) return
        problem(
            "${time.clock} lies outside this AWAY block, which runs from ${block.from.clock} to ${block.to.clock}.",
            ref,
        )
    }

    private fun taken(
        phone: Placed<StoryNote.Phone>,
        latest: StoryInstant,
    ): StoryInstant {
        val from = checkNotNull(phone.note.from)
        val here = StoryInstant(latest.date, from)
        val back = latest - here
        val again = "again" in phone.words
        val doubt =
            if (again) {
                refused(from, latest, back)
            } else {
                unsaid(from, latest, back).takeIf {
                    "next" !in
                        phone.words
                }
            }
        doubt?.let { problem(it, phone.note.ref) }
        return if (again || back <= NONE) here else here + DAY
    }

    private fun refused(
        from: StoryClock,
        latest: StoryInstant,
        back: Long,
    ): String? =
        when {
            back < NONE -> "$from is later than ${latest.clock} above. The clock can go back inside one day only."
            back > MOST_BACK -> "The clock goes back from ${latest.clock} to $from. Ten hours are the most."
            else -> null
        }

    /** Far back can only be the next day. Near back could be either, and the wrong one would show the player a wrong date. */
    private fun unsaid(
        from: StoryClock,
        latest: StoryInstant,
        back: Long,
    ): String? =
        "$from is earlier than ${latest.clock} above. End the note with 'the same day again' or 'the next day'."
            .takeIf { back in ONE..MOST_BACK }

    /** Both ends lie before the minute in which the phone is taken up, the night before if need be. */
    private fun before(
        note: StoryNote.Away,
        taken: StoryInstant,
    ): Meanwhile {
        val to = note.to.lastBefore(taken)
        if (taken - to > DAY - MOST_BACK) {
            problem("This block ends at ${note.to}, after the phone was taken up at ${taken.clock}.", note.ref)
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
