package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.ItemsPrefix
import studio.engine.query.DayBreaks
import studio.engine.query.TimelineRow
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DayBreaksTest {
    @Test
    fun leapDayRollsOverWithoutRekeyingOrSplittingTheSameDay() {
        val history = StoryDate(YEAR, FEBRUARY, EARLY)
        val leap = StoryDate(YEAR, FEBRUARY, LEAP)
        val march = StoryDate(YEAR, MARCH, FIRST)
        val dates = listOf(history, leap, leap, march)
        val rows = dates.indices.map { TimelineRow.ActionRow(it.toLong() + FIRST, "Action") }
        val dated = DayBreaks.insert(rows) { dates[it.seq.toInt() - FIRST] }
        val breaks = dated.filterIsInstance<TimelineRow.DateRow>()
        assertEquals(listOf(history, leap, march), breaks.map { it.date })
        assertEquals(rows, dated.filterIsInstance<TimelineRow.Item>())
        assertEquals(dated.size, dated.distinctBy { it.key }.size)
        val marker = breaks.single { it.date == leap }
        val key = marker.key
        val lexicon = Lexicon(emptyMap())
        assertEquals("Today", DayBreaks.Labels(leap, lexicon).label(marker.date))
        val later = DayBreaks.Labels(march, lexicon)
        assertEquals("Yesterday", later.label(marker.date))
        assertEquals(history.format(), later.label(history))
        assertEquals(key, marker.key)
        assertNull(DayBreaks.before(leap, leap, key))
    }

    @Test
    fun customWordsCrossTheYearBoundary() {
        val words = Lexicon(mapOf("chat.yesterday" to "Earlier", "chat.today" to "Current"))
        val newYear = StoryDate(YEAR, FIRST, FIRST)
        val labels = DayBreaks.Labels(newYear, words)
        assertEquals("Earlier", labels.label(StoryDate(YEAR - FIRST, DECEMBER, LAST)))
        assertEquals("Current", labels.label(newYear))
        assertTrue(DayBreaks.insert(emptyList()) { newYear }.isEmpty())
    }

    @Test
    fun mountedPrefixAddsTheSeedAndMidnightMarkersOnlyWhenRevealed() {
        val history = StoryDate(YEAR, FEBRUARY, EARLY)
        val leap = StoryDate(YEAR, FEBRUARY, LEAP)
        val march = StoryDate(YEAR, MARCH, FIRST)

        fun row(
            seq: Int,
            date: StoryDate,
        ) = Item.Narration(seq, StoryInstant(date, StoryClock(MIDNIGHT)), listOf("Beat"))
        val rows = persistentListOf(row(-FIRST, history), row(MIDNIGHT, leap), row(FIRST, leap), row(NEXT, march))
        val early = ItemsPrefix(rows, FIRST)
        val latest = ItemsPrefix(rows, NEXT)
        assertEquals(listOf(history, leap), early.indices.mapNotNull(early::dayBreak))
        assertNull(early.dayBreak(early.size))
        assertEquals(listOf(history, leap, march), latest.indices.mapNotNull(latest::dayBreak))
        assertEquals(early.dayBreak(FIRST), latest.dayBreak(FIRST))
    }

    private companion object {
        const val NEXT = 2
        const val MIDNIGHT = 0
        const val YEAR = 2024
        const val FIRST = 1
        const val FEBRUARY = 2
        const val MARCH = 3
        const val DECEMBER = 12
        const val EARLY = 19
        const val LEAP = 29
        const val LAST = 31
    }
}
