package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.Decision
import studio.kernel.StoryInstant

class DecisionsSheetTest {
    private fun title(active: Int? = 3): TitleHistory {
        val snapshot = TitleHistory.Snapshot(2, active, 4)
        return checkNotNull(
            TitleHistory.from(
                4, snapshot, { TitleHistory.Episode("e$it", null) }, { TitleHistory.Finished(snapshot, it, null) },
            ),
        )
    }

    private val page = title()
    private val shown = page.rows[1] as TitleHistory.Done
    private val items = List(6) {
        Decision(" q$it ", if (it == 2) "τ" else " a$it ", StoryInstant(1439L + it / 2), it == 2)
    }

    @Test
    fun sixRowsIncludingTimeoutKeepRoleOrderAndClockTies() {
        var calls = 0
        val sheet = checkNotNull(DecisionsSheet.open(shown, { page }) { episode ->
            calls++
            assertEquals(2, episode)
            DecisionsSheet.Selection(shown, items)
        })
        assertEquals(1, calls)
        assertEquals(items.size, sheet.rows.size)
        assertEquals(items.map { it.at }, sheet.rows.map { it.at })
        assertEquals(items.map { it.prompt }, sheet.rows.map { it.secondaryPrompt })
        assertEquals(items.map { it.chosen }, sheet.rows.map { it.primaryChoice })
        assertEquals("τ", sheet.rows[2].primaryChoice)
        sheet.rows.forEach { assertNull(it.shareSlot) }
    }

    @Test
    fun activeNotStartedAndLockedRowsNeverReadDecisions() {
        for (title in listOf(page, title(null))) {
            for (row in title.rows.drop(2)) {
                assertNull(DecisionsSheet.open(row, { title }) { error("unfinished") })
            }
        }
    }

    @Test
    fun outsideTheTitlePageOrWithAStaleRowNothingOpens() {
        assertNull(DecisionsSheet.open(shown, { null }) { error("phone") })
        assertNull(DecisionsSheet.open(shown, { title() }) { error("changed selection") })
        assertNull(DecisionsSheet.open(shown.copy(), { page }) { error("copied row") })
    }

    @Test
    fun missingOrMisboundResultsFailClosed() {
        assertNull(DecisionsSheet.open(shown, { page }) { null })
        for (owner in listOf(page.rows.first() as TitleHistory.Done, shown.copy())) {
            assertNull(DecisionsSheet.open(shown, { page }) { DecisionsSheet.Selection(owner, items) })
        }
    }

    @Test
    fun departureOrEqualLookingReplacementDuringReadDropsPendingSheet() {
        for (next in listOf(null, title())) {
            var current: TitleHistory? = page
            assertNull(DecisionsSheet.open(shown, { current }) {
                current = next
                DecisionsSheet.Selection(shown, items)
            })
        }
    }

    @Test
    fun emptyIsAValidFinishedProjection() {
        val sheet = DecisionsSheet.open(shown, { page }) { DecisionsSheet.Selection(shown, emptyList()) }
        assertTrue(checkNotNull(sheet).rows.isEmpty())
    }

    @Test
    fun visibleRowsAreDetachedAndHaveNoStoredSlotOrScore() {
        val supplied = items.toMutableList()
        val sheet = checkNotNull(DecisionsSheet.open(shown, { page }) { DecisionsSheet.Selection(shown, supplied) })
        supplied.clear()
        assertEquals(6, sheet.rows.size)
        assertThrows(UnsupportedOperationException::class.java) { (sheet.rows as MutableList<*>).clear() }
        val fields = DecisionsSheet.Row::class.java.declaredFields.map { it.name }
        assertEquals(setOf("at", "secondaryPrompt", "primaryChoice"), fields.toSet())
    }
}
