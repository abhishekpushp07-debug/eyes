package studio.surfaces.timeline

import studio.kernel.StoryDate

/** The few words that are not written on any paper, in the language of the title. */
internal interface NightSpeech {
    /** Day and month, read the same way as the day in a chat. */
    fun day(date: StoryDate): String

    /** A length of time with its unit in the right form. */
    fun length(minutes: Int): String
}
