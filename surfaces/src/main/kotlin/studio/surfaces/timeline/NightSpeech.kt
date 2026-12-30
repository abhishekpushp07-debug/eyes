package studio.surfaces.timeline

import studio.kernel.StoryDate
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact

/** The few words that are not written on any paper, in the language of the title. */
internal interface NightSpeech {
    /** Day and month, read the same way as the day in a chat. */
    fun day(date: StoryDate): String

    /** A length of time with its unit in the right form. */
    fun length(minutes: Int): String

    /** The name of a clock and how wrong it is. */
    fun clock(dial: NightDial): String

    /** The same once it stands at its true time. A reader does not see where its hand is. */
    fun right(dial: NightDial): String

    /** Asked after a miss that this clock would have saved. */
    fun forgotten(dial: NightDial): String

    /** A time, or a length, that somebody was not sure of. A bare number would claim more than he did. */
    fun about(said: String): String

    /** When it began, as sure as he was who said it. */
    fun at(fact: LaneFact): String

    /** Nobody vouches for these minutes. Not [sure] when somebody may have meant one of them. */
    fun silence(
        gap: Gap,
        sure: Boolean,
    ): String

    /** Two papers and one minute, said as evenly as the thread is drawn. */
    fun split(
        first: LaneFact,
        second: LaneFact,
        one: String,
        other: String,
    ): String

    /** The time as the paper prints it and, only where a turned clock moved it, the true one. */
    fun time(fact: LaneFact): List<String>
}
