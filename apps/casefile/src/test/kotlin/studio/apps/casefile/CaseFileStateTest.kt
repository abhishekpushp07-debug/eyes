package studio.apps.casefile

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.query.CaseFile
import studio.kernel.ContactId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CaseFileStateTest {
    private val state = CaseFileState()
    private val page get() = state.page.value

    private fun keys() = page.sheets.map { it.key }

    private fun unfolded() = page.sheets.filter { it.unfolded }.map { it.day.number }

    @Test
    fun `the newest day is on top and lies open, and at most three lines are owed`() {
        state.show(EveningSample.file())
        assertEquals("10 Mar 2028", keys().first())
        assertEquals(listOf(EveningSample.LAST), unfolded())
        assertEquals(EveningSample.file().open.take(SOME), page.open)
        assertTrue(page.sheets.first().today && page.sheets.drop(ONE).none { it.today })
    }

    /** Beside its day, folded or not, and beside no other. */
    @Test
    fun `whom he suspected at night stands beside that day`() {
        state.show(EveningSample.suspected())
        val nights = page.sheets.filter { it.night != null }.associate { it.day.number to it.night?.contact }
        assertEquals(
            mapOf<Int?, ContactId?>(
                EveningSample.EIGHTH to ContactId("wick"),
                EveningSample.FOURTH to EveningSample.tarn,
            ),
            nights,
        )
        state.choose(EveningSample.tarn)
        assertTrue(page.sheets.none { it.night != null }, "both evenings were with Olm alone")
    }

    @Test
    fun `unfolding and choosing a face and coming back keep the place`() {
        state.show(EveningSample.file())
        state.fold(EveningSample.date(SOME))
        val all = Place("4 Mar 2028", OFFSET)
        state.read(null, all)

        state.choose(EveningSample.olm)
        assertNull(state.place())
        assertTrue(page.open.isEmpty() && page.sheets.all { EveningSample.olm in it.day.people })
        assertEquals(EveningSample.LAST / PAIR, page.sheets.size)
        val his = Place("8 Mar 2028", EveningSample.NONE)
        state.read(EveningSample.olm, his)
        state.fold(EveningSample.date(FACED))

        state.choose(EveningSample.olm)
        assertEquals(all, state.place())
        assertEquals(listOf(EveningSample.LAST, FACED, SOME), unfolded())

        state.enter()
        state.show(EveningSample.file())
        assertEquals(all, state.place())
        assertEquals(listOf(EveningSample.LAST, FACED, SOME), unfolded())
        state.choose(EveningSample.olm)
        assertEquals(his, state.place())
        state.choose(EveningSample.tarn)
        assertEquals(EveningSample.tarn, page.face)
    }

    @Test
    fun `a new reveal adds a row and moves nothing that he reads`() {
        val before = EveningSample.file(days = SOME, open = ONE)
        state.show(before)
        val (rows, open) = keys() to page.open

        val today = before.days.last()
        val longer = today.copy(moments = today.moments.adding(EveningSample.day(FACED).moments.first()))
        val more = EveningSample.file(open = PAIR).open
        state.show(before.copy(days = before.days.removing(today).adding(longer), open = more))
        assertEquals(rows, keys())
        assertEquals(open, page.open)
        assertEquals(
            today.moments,
            page.sheets
                .first()
                .day.moments
                .dropLast(ONE),
        )

        state.show(EveningSample.file(days = SOME.inc(), open = PAIR))
        assertEquals(rows, keys().drop(ONE))
        assertEquals(listOf(SOME.inc(), SOME), unfolded(), "yesterday still lies open")
        state.enter()
        state.show(EveningSample.file(days = SOME.inc(), open = PAIR))
        assertEquals(more, page.open)
    }

    @Test
    fun `today stays folded when something new comes`() {
        val before = EveningSample.file(days = SOME)
        state.show(before)
        val today = before.days.last()
        state.fold(today.date)
        val longer = today.copy(moments = today.moments.adding(EveningSample.day(FACED).moments.first()))
        state.show(before.copy(days = before.days.removing(today).adding(longer)))
        assertEquals(emptyList(), unfolded())
        assertEquals(longer, page.sheets.first().day)
    }

    @Test
    fun `no sheet is called today before that day has an entry`() {
        state.show(EveningSample.file(days = SOME), EveningSample.date(FACED))
        assertTrue(page.sheets.none { it.today })
        state.show(EveningSample.file(days = FACED), EveningSample.date(FACED))
        assertEquals(listOf(FACED), today())
        state.choose(EveningSample.olm)
        assertEquals(listOf(FACED), today())
        state.choose(EveningSample.tarn)
        assertTrue(page.sheets.isNotEmpty() && page.sheets.none { it.today })
    }

    private fun today() = page.sheets.filter { it.today }.map { it.day.number }

    /** He begins an evening anew and has not met her yet. Without her face at the edge nothing brings the days back. */
    @Test
    fun `whoever is not in the file any more hides no day`() {
        val all = EveningSample.file()
        val (olm, others) = all.people.partition { it.contact == EveningSample.olm }
        for (left in listOf(others, olm, emptyList())) {
            state.show(all)
            state.choose(EveningSample.olm)
            assertTrue(page.sheets.size < EveningSample.LAST)
            state.show(all.copy(people = left.toPersistentList()))
            assertNull(page.face)
            assertEquals(EveningSample.LAST, page.sheets.size)
            assertEquals(all.open.take(SOME), page.open)
        }
    }

    @Test
    fun `a folded day shows what weighs most`() {
        val day = EveningSample.day(FACED, moments = FACED)
        state.show(CaseFile(days = persistentListOf(day)))
        assertEquals(
            CaseFile.MomentKind.OPENED,
            page.sheets
                .single()
                .line
                ?.kind,
        )
    }

    private companion object {
        const val ONE = 1
        const val PAIR = 2
        const val SOME = 3
        const val FACED = 6
        const val OFFSET = 17
    }
}
