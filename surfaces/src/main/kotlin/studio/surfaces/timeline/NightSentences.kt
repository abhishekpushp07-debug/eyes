package studio.surfaces.timeline

import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.story.LaneFact
import studio.script.model.words.P67Words
import kotlin.math.abs

/** What the tool says in the language of the title. The words of the papers are never touched. */
internal class NightSentences(
    private val words: Lexicon,
) : NightSpeech {
    /** Day and month. The year is on the papers. */
    override fun day(date: StoryDate): String = date.format().substringBeforeLast(' ')

    /** `1 hour 5 minutes`: every number with its unit in the right form. */
    override fun length(minutes: Int): String {
        val hours = minutes / HOUR
        val rest = minutes % HOUR
        return listOfNotNull(
            count(hours, P67Words.HOUR, P67Words.HOURS).takeIf { hours > NONE },
            count(rest, P67Words.MINUTE, P67Words.MINUTES).takeIf { rest > NONE || hours == NONE },
        ).joinToString(" ")
    }

    private fun count(
        count: Int,
        one: String,
        many: String,
    ) = if (count == ONE) words.text(one) else words.text(many, "count" to "$count")

    /** What a clock must be given back is what it is ahead: an offset of minus seven is seven minutes fast. */
    override fun clock(dial: NightDial): String {
        val key = if (dial.offset < NONE) P67Words.CLOCK_FAST else P67Words.CLOCK_SLOW
        return words.text(key, "clock" to dial.name, "length" to length(abs(dial.offset)))
    }

    override fun right(dial: NightDial): String = words.text(P67Words.CLOCK_RIGHT, "clock" to clock(dial))

    /** After a miss that a turned clock would have saved. Only the name: which way it is wrong stands in the sentence. */
    override fun forgotten(dial: NightDial): String = words.text(P67Words.CLOCK_FORGOTTEN, "clock" to dial.name)

    override fun silence(
        from: StoryClock,
        to: StoryClock,
        minutes: Int,
    ): String = words.text(P67Words.SILENCE, "from" to from.format(), "to" to to.format(), "length" to length(minutes))

    /** Two papers and one minute, said as evenly as the thread is drawn. */
    override fun split(
        time: StoryClock,
        one: String,
        other: String,
    ): String = words.text(P67Words.SPLIT, "time" to time.format(), "one" to one, "other" to other)

    /** A time nobody corrected needs no word beside it. */
    override fun time(fact: LaneFact): List<String> {
        val printed = span(fact.shown, fact.lasts)
        if (fact.at == fact.shown) return listOf(printed)
        val real = span(fact.at, fact.lasts)
        val other = if (fact.at.date == fact.shown.date) real else "${day(fact.at.date)} · $real"
        return listOf(words.text(P67Words.PRINTED, "time" to printed), words.text(P67Words.REALLY, "time" to other))
    }

    private fun span(
        from: StoryInstant,
        minutes: Int,
    ): String =
        listOf(from, from + minutes.toLong())
            .distinct()
            .joinToString(" – ") { it.clock.format() }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val HOUR = 60
    }
}
