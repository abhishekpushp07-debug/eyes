package studio.apps.social.feed

import studio.kernel.Lexicon
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.words.P63Words

private const val DAWN = 240
private const val NOON = 720
private const val DUSK = 1_080
private const val DAY = 1_440L

/**
 * When something was, in the words he would use himself: the bare minute while it is still the same night or the same day, and
 * from further off "last night, 23:40" or "this morning, 08:10". Counted by the clock of the story, never by that of his phone.
 */
internal fun Lexicon.moment(
    at: StoryInstant?,
    now: StoryInstant?,
): String {
    val time = at?.clock?.format() ?: return ""
    val key = if (now == null) P63Words.MOMENT_DAY else at.name(now) ?: return time
    return text(key, "day" to at.date.format(), "time" to time)
}

/** Null while the minute alone is enough. */
private fun StoryInstant.name(now: StoryInstant): String? {
    val night = night()
    val before = (now + -DAY).date
    return when {
        date == now.date && clock.minuteOfDay in DAWN..<NOON -> P63Words.MOMENT_MORNING
        night != null && night == now.night() -> null
        night == before -> P63Words.MOMENT_NIGHT
        date == now.date -> null
        date == before -> P63Words.MOMENT_YESTERDAY
        else -> P63Words.MOMENT_DAY
    }
}

/** The evening that a minute of the night belongs to, also after midnight. By day there is none. */
private fun StoryInstant.night(): StoryDate? = (this + -DAWN.toLong()).date.takeIf { clock.minuteOfDay !in DAWN..<DUSK }
