package studio.apps.social.feed

import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.words.P63Words
import kotlin.test.Test
import kotlin.test.assertEquals

/** Two minutes with the same numbers are never the same words, unless they are the same minute. */
@Suppress("MagicNumber")
internal class MomentsTest {
    private fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
    ) = StoryInstant(StoryDate(2030, 3, day), StoryClock(hour * 60 + minute))

    private fun said(
        at: StoryInstant?,
        now: StoryInstant?,
        language: String = "en",
    ) = Words.of(language).moment(at, now)

    @Test
    fun aStoryOfLastNightIsGoneThisMorning() {
        val now = at(15, 8, 30)
        val told = listOf(at(14, 8, 10), at(14, 23, 40), at(15, 0, 30), at(15, 8, 10))
        val english = listOf("yesterday, 08:10", "last night, 23:40", "last night, 00:30", "this morning, 08:10")
        assertEquals(english, told.map { said(it, now) })
        val hinglish =
            listOf(
                P63Words.MOMENT_YESTERDAY to "08:10",
                P63Words.MOMENT_NIGHT to "23:40",
                P63Words.MOMENT_NIGHT to "00:30",
                P63Words.MOMENT_MORNING to "08:10",
            ).map { (row, time) -> Words.of("hi-Latn").text(row, "time" to time) }
        assertEquals(hinglish, told.map { said(it, now, "hi-Latn") })
        assertEquals(
            listOf("कल, 08:10", "कल रात, 23:40", "कल रात, 00:30", "आज सुबह, 08:10"),
            told.map { said(it, now, "hi") },
        )
    }

    /** At one in the morning ten in the evening was not last night. It still is this one. */
    @Test
    fun oneNightHasOnlyItsMinutes() {
        assertEquals("23:40", said(at(14, 23, 40), at(15, 1)))
        assertEquals("22:00", said(at(14, 22), at(14, 23)))
        assertEquals("last night, 23:40", said(at(14, 23, 40), at(15, 4)))
    }

    @Test
    fun laterOnTheSameDayTheMinuteIsEnough() {
        assertEquals("14:10", said(at(15, 14, 10), at(15, 20)))
        assertEquals("this morning, 08:10", said(at(15, 8, 10), at(15, 20)))
        assertEquals("last night, 23:40", said(at(14, 23, 40), at(15, 23, 50)))
    }

    @Test
    fun whatIsLongerAgoHasItsDate() {
        assertEquals("13 Mar 2030, 23:40", said(at(13, 23, 40), at(15, 8)))
        assertEquals("28 Feb 2030, 08:10", said(StoryInstant(StoryDate(2030, 2, 28), StoryClock(490)), at(2, 8)))
        assertEquals("yesterday, 08:10", said(StoryInstant(StoryDate(2030, 2, 28), StoryClock(490)), at(1, 8, 10)))
    }

    /** A line without a clock has no moment, and nobody makes one up for it. */
    @Test
    fun whatHasNoMinuteSaysNone() {
        assertEquals("", said(null, at(15, 8)))
        assertEquals("14 Mar 2030, 08:10", said(at(14, 8, 10), null))
    }
}
