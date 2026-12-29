package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.engine.search.DateTokens
import studio.engine.search.RevealedDateField
import studio.engine.search.syntheticFields
import studio.script.model.DateForms
import studio.surfaces.search.DaySearch
import studio.surfaces.search.DaySearch.Row
import studio.surfaces.search.DaySearch.Source
import studio.surfaces.search.replaceRevealed
import studio.surfaces.search.replaceFields

internal class RevealedDatesTest {
    private val tokens = DateTokens(DateForms(mapOf("M" to 2), listOf("/"), listOf("D")))
    private val search = DaySearch<Int>(emptyList())

    @Test fun originalFieldsDriveBothWheelsAndRouteWithoutRewritingOrRepeatingTheText() {
        val line = Row(Source.PAPER_LINE, "A", "  29 M 2004… 29/2/2004, 29 D\n", 7)
        val rows = listOf(
            line, Row(Source.MESSAGE, "B", "29/02/2008", 8), Row(Source.PIN, "C", "29 m 2000", 9),
            Row(Source.INFO, "E", "29 D", 10), Row(Source.MESSAGE, "F", "31/4, 7 X", 11),
        )
        assertTrue(search.replaceRevealed(tokens) { rows })
        assertEquals(listOf(2), search.months)
        assertEquals(listOf(29), search.days(2))
        val groups = search.groups(29, 2)
        assertEquals(listOf(2000, 2004, 2008, null), groups.map { it.year })
        assertEquals(listOf(rows[2], line, rows[1], rows[3]), groups.map { it.rows.single() })
        assertTrue(search.route(29, 2, groups[1], line) { it == 7 })
    }

    @Test fun restoreRetiresActionsBeforeReadingAndABareDayCannotReopenTheOldMonth() {
        val old = Row(Source.MESSAGE, "A", "29/2", 1)
        assertTrue(search.replaceRevealed(tokens) { listOf(old) })
        val group = search.groups(29, 2).single()
        assertTrue(search.replaceRevealed(tokens) {
            assertFalse(search.route(29, 2, group, old) { error("stale") })
            listOf(Row(Source.INFO, "B", "29 D", 2), Row(Source.PIN, "C", "29/3", 3))
        })
        assertEquals(listOf(3), search.months)
        assertTrue(search.groups(29, 2).isEmpty())
        assertEquals(listOf(3, 2), search.groups(29, 3).single().rows.map { it.target })
    }

    @Test fun sameRevealedStreamFeedsSearchAndDatesBeforePunctuationIsLost() {
        val dates = DaySearch<RevealedDateField<String>>(emptyList())
        assertTrue(dates.replaceFields({ "L" }) { syntheticFields(6) })
        assertEquals(listOf(2), dates.months)
        assertEquals(listOf(29), dates.days(2))
        val groups = dates.groups(29, 2)
        assertEquals(listOf(2000, 2004, 2008, null), groups.map { it.year })
        assertEquals(listOf(Source.PAPER_LINE, Source.PIN, Source.MESSAGE, Source.INFO, Source.PIN),
            groups.flatMap { it.rows }.map { it.source })
        val message = groups[1].rows.last()
        assertEquals("  29/2/2004… 29 D\n", message.text)
        assertEquals("L", message.label)
        assertTrue(dates.route(29, 2, groups[1], message) { it.context == "A" && it.seq == 7L })
        assertEquals("29 D", groups.last().rows.single().text)
    }

    @Test fun rollbackToAnEmptyRevealedStreamRetiresBothWheelsAndOldFieldTargets() {
        val dates = DaySearch<RevealedDateField<String>>(emptyList())
        assertTrue(dates.replaceFields({ "L" }) { syntheticFields(7) })
        val march = dates.groups(7, 3).single()
        assertTrue(dates.replaceFields({ error("no visible labels") }) {
            assertFalse(dates.route(7, 3, march, march.rows.single()) { error("old slot") })
            syntheticFields(0)
        })
        assertTrue(dates.months.isEmpty())
        assertTrue(dates.days(3).isEmpty())
        assertTrue(dates.groups(7, 3).isEmpty())
    }
}
