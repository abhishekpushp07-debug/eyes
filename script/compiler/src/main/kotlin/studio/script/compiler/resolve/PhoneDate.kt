package studio.script.compiler.resolve

import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.sem.DayPhrase
import studio.script.compiler.sem.DayWord

/** The date of the hour in a PHONE note, seen from the latest minute above it. Where two dates fit, both are named. */
internal object PhoneDate {
    /** Where the note sets the clock, and what the writer has to say more clearly. */
    fun of(
        phrase: DayPhrase?,
        from: StoryClock,
        latest: StoryInstant,
    ): Pair<StoryInstant, String?> {
        val here = StoryInstant(latest.date, from)
        val before = from.lastBefore(latest)
        val back = latest - before
        return when (phrase?.kind) {
            DayWord.AGAIN -> {
                val far =
                    if (here > latest) {
                        "$from comes after ${latest.clock} above. For this day leave '$phrase' out, and the day before is " +
                            "too far. Ten hours are the most to go back."
                    } else {
                        "$from is far before ${latest.clock}. Ten hours are the most to go back."
                    }
                before to far.takeIf { back > MOST_BACK }
            }

            DayWord.NEXT -> {
                next(phrase, here, latest)
            }

            DayWord.LATER -> {
                here to "$from is not later than ${latest.clock} above.".takeIf { here <= latest }
            }

            null -> {
                (if (back == NONE) here else before + DAY) to
                    unsaid(here, latest).takeIf { back in ONE..MOST_BACK }
            }
        }
    }

    /** Before the sun is up the night may still belong to the day before, so its "next evening" could be either one. */
    private fun next(
        phrase: DayPhrase,
        here: StoryInstant,
        latest: StoryInstant,
    ): Pair<StoryInstant, String?> {
        val tomorrow = here + DAY
        val hour = latest.clock.minuteOfDay
        return when {
            phrase.word == NIGHT && here.clock.minuteOfDay < DAWN && hour >= NOON -> {
                tomorrow to "'$phrase' could be ${tomorrow.date} or ${(tomorrow + DAY).date}. " +
                    "Without these words it is ${tomorrow.date}."
            }

            phrase.word == ANY_HOUR || here <= latest || hour >= MORNING -> {
                tomorrow to null
            }

            phrase.word == EARLY && hour < DAWN -> {
                here to null
            }

            else -> {
                tomorrow to "'$phrase' could be ${here.date} or ${tomorrow.date}. " +
                    "Write 'later the same day' for the first or 'the next day' for the second."
            }
        }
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

    const val MOST_BACK = 600L
    const val DAY = 1440L
    private const val NONE = 0L
    const val ONE = 1L
    private const val DAWN = 240
    private const val MORNING = 420
    private const val NOON = 720
    private const val ANY_HOUR = "day"
    private const val EARLY = "morning"
    private const val NIGHT = "night"
}

/** The last moment with this hour that is not after [end]. */
internal fun StoryClock.lastBefore(end: StoryInstant): StoryInstant =
    StoryInstant(end.date, this).let { if (it > end) it + -PhoneDate.DAY else it }
