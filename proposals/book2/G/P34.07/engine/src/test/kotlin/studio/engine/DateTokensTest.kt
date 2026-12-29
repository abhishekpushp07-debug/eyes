package studio.engine

import org.junit.Assert.*
import org.junit.Test
import studio.engine.search.*
import studio.script.model.DateForms

internal class DateTokensTest {
    private val tokens = DateTokens(DateForms(
        mapOf("February" to 2, "Feb." to 2, "फरवरी" to 2), listOf("/", "."), listOf("ko", "को")
    ))
    private fun entry(n: Int) = SearchEntry(Location("ctx", n.toLong(), SearchField.MESSAGE), null)

    @Test fun fullAndAbbreviatedAndNumericDatesFoldTogether() {
        val leap = DayKey(29, 2, 2016)
        for (text in listOf("29 FEBRUARY 2016", "29/02/2016", "29 Feb. 2016", "29 फरवरी 2016")) {
            assertEquals(setOf(leap), tokens.keys(text))
        }
        assertEquals(setOf(leap.copy(year = null)), tokens.keys("29 February. 29/2 29.02"))
        assertEquals(setOf(DayKey(29, null, null)), tokens.keys("29 ko, 29 को"))
    }

    @Test fun countsPartialWordsAndInvalidDatesStayOut() {
        for (text in listOf("29/2-2019", "29/2/", "2019-29/2", "29 February 2019x",
            "24 bottles", "para 6", "29 kot", "1 Februaryish", "29-2", "0 ko", "20/13",
            "29/2/2019", "31/04", "1/2/00", "4/2/0000", "42/2/3", "1.02/2020", "abc1/2", "5/2b")) {
            assertTrue(text, tokens.keys(text).isEmpty())
        }
    }

    @Test fun emptyVocabularyAndLiteralDots() {
        assertTrue(DateTokens(DateForms(emptyMap(), emptyList(), emptyList())).keys("2/3 4 ko").isEmpty())
        assertTrue(tokens.keys("1x2 2 Febx").isEmpty())
    }

    @Test fun revealSnapshotsAreIndependentAndDayOnlyMentionsComeLast() {
        val first = DateIndex<String>(tokens).plus(entry(1), "29 ko")
        val second = first.plus(entry(2), "29/2/2020, 29 ko").plus(entry(3), "29 February 2016")
            .plus(entry(4), "29/2").plus(entry(5), "29/3")
        assertTrue(first.query(29, 2).isEmpty())
        assertEquals(listOf(3L, 2L, 4L, 1L), second.query(29, 2).map { it.entry.location.seq })
        assertEquals(listOf(5L, 2L, 1L), second.query(29, 3).map { it.entry.location.seq })
        assertTrue(second.query(31, 2).isEmpty())
        assertSame(second, second.plus(entry(6), "6 units"))
    }

    @Test fun syntheticSeasonLookup() {
        var index = DateIndex<String>(tokens)
        repeat(5000) { index = index.plus(entry(it), "${it % 28 + 1}/2/${2000 + it % 20}") }
        repeat(10) { index.query(7, 2) }
        val times = LongArray(21) {
            val start = System.nanoTime()
            val results = index.query(7, 2)
            val elapsed = System.nanoTime() - start
            assertEquals(179, results.size)
            elapsed
        }
        println("Synthetic warm JVM median ns " + times.sorted()[10])
    }
}
