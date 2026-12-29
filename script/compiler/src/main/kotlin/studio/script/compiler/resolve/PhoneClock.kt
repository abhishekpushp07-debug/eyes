package studio.script.compiler.resolve

import studio.kernel.FlagExpr
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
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
    private val begin: StoryInstant,
) {
    val problems: MutableList<Problem> = mutableListOf()
    private val turns = notes.notes<StoryNote.Phone>().map { it.note }.associateBy { it.ref }
    private val away = notes.notes<StoryNote.Away>().associateBy { it.note.ref }
    private val ends = notes.notes<StoryNote.AwayEnd>().mapTo(mutableSetOf()) { it.note.ref }
    private var meanwhile: Meanwhile? = null
    private var told = false

    /** The rules of this file and the clock of a road are for episodes on several phones. */
    val used: Boolean get() = turns.isNotEmpty()

    fun sets(ref: SourceRef): Boolean = turns[ref]?.from != null || ref in away || ref in ends

    fun changes(ref: SourceRef): Boolean = ref in turns

    /** Where the clock stands at this line, when [latest] is the latest minute before it and [floor] that of another road. */
    fun start(
        ref: SourceRef,
        latest: StoryInstant,
        floor: Floor?,
    ): StoryInstant {
        turns[ref]?.let {
            meanwhile = null
            return taken(it, latest, floor)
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
        latest: StoryInstant,
        floor: Floor?,
    ) {
        told = true
        val block = meanwhile
        val message =
            when {
                floor != null && time < floor.at -> {
                    "${time.clock} lies before ${floor.at.clock}. ${floor.words}"
                }

                block != null && time !in block.from..block.to -> {
                    "${time.clock} lies outside this AWAY block, which runs from ${block.from.clock} to ${block.to.clock}."
                }

                else -> {
                    leap(time, latest)
                }
            }
        message?.let { problem(it, ref) }
    }

    /** A step ahead that is as well a short one back. On one phone the clock takes it for the short one and says so. */
    private fun leap(
        time: StoryInstant,
        latest: StoryInstant,
    ): String? {
        val before = time + -PhoneDate.DAY
        if (!used || before < begin || latest - before !in PhoneDate.ONE..PhoneDate.MOST_BACK) return null
        return "After ${latest.clock} this could be ${before.date} or ${time.date}. What came before the phone was " +
            "taken up stands under '# AWAY: 23:00 to 00:10', a later part of the day under its own '# PHONE:' note."
    }

    private fun taken(
        note: StoryNote.Phone,
        latest: StoryInstant,
        floor: Floor?,
    ): StoryInstant {
        val after = maxOf(latest, floor?.at ?: latest)
        val from = note.from ?: return after
        if (told) {
            val (start, doubt) = PhoneDate.of(note.day, from, after)
            val short = if (note.day?.kind == DayWord.AGAIN) start else PhoneDate.of(note.day, from, latest).first
            val roads =
                "${floor?.words} So this could be ${short.date} or ${start.date}. " +
                    "End the note with 'the next day' or leave such words out."
            (doubt ?: roads.takeIf { short.date != start.date })?.let { problem(it, note.ref) }
            return start
        }
        told = true
        note.day?.let {
            problem("The first phone takes its date from the first line of the episode. Leave '$it' out.", note.ref)
        }
        return StoryInstant(latest.date, from)
    }

    /** Both ends lie before the minute in which the phone is taken up, the night before if need be. */
    private fun before(
        note: StoryNote.Away,
        taken: StoryInstant,
    ): Meanwhile {
        val to = note.to.lastBefore(taken)
        if (to.date != taken.date && taken - to > PhoneDate.DAY - PhoneDate.MOST_BACK) {
            val message = "This block ends at ${note.to}, after the phone was taken up at ${taken.clock}"
            problem("$message or more than 14 hours before it.", note.ref)
        }
        return Meanwhile(note.from.lastBefore(to), to, taken)
    }

    private fun problem(
        message: String,
        ref: SourceRef,
    ) {
        problems.add(Problem(ProblemCode.STORY_PHONE_CLOCK, Severity.ERROR, message, ref))
    }

    /** The minute that the next timed line may not overtake, and why. With a [road] only for whoever took that one. */
    class Floor(
        val at: StoryInstant,
        val words: String,
        private val road: FlagExpr? = null,
    ) {
        fun standsOn(other: FlagExpr): Boolean = road == null || other.terms.containsAll(road.terms)
    }

    private class Meanwhile(
        val from: StoryInstant,
        val to: StoryInstant,
        val taken: StoryInstant,
    )
}
