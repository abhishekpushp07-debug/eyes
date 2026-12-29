package studio.script.model.story

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.story.EndingTable.Ending
import studio.script.model.story.EndingTable.Row
import studio.script.model.story.EndingTable.Settled
import studio.script.model.story.EndingTable.Turn
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class EndingTableTest {
    private val left = Settled(FINALE, QUESTION, LEFT)
    private val right = Settled(FINALE, QUESTION, RIGHT)

    /** Shut: neither A nor C. Gone: A or C, and he chose the right one. Open: the rest. */
    private val table =
        EndingTable(
            FINALE,
            listOf(
                Ending(EndingId("open"), "The open door", listOf(row("A", left), row("-A+C", left))),
                Ending(EndingId("gone"), "Nobody there", listOf(row("A", right), row("C-A", right))),
                Ending(EndingId("shut"), "The shut door", listOf(row("-A-C"))),
            ),
        )

    private fun row(
        flags: String,
        vararg chose: Settled,
    ) = Row(checkNotNull(FlagExpr.parse(flags).getOrNull()), chose.asList())

    private fun flags(vararg names: String) = names.mapTo(mutableSetOf(), ::FlagId)

    @Test
    fun flagsAndChoicesTogetherDecide() {
        for (held in listOf(flags("A"), flags("C"), flags("A", "C"), flags("A", "B"))) {
            assertEquals("open", table.of(held, setOf(left))?.id?.value, "$held")
            assertEquals("gone", table.of(held, setOf(right))?.id?.value, "$held")
        }
        for (settled in listOf(
            emptySet(),
            setOf(left),
            setOf(right),
        )) {
            assertEquals("shut", table.of(flags("B"), settled)?.id?.value)
        }
    }

    /** A comma between two choices means both. */
    @Test
    fun aRowMayAskForTwoChoices() {
        val early = Settled(FINALE.dec(), QUESTION, LEFT)
        val both = Row(chose = listOf(early, right))
        assertTrue(both.holds(emptySet(), setOf(left, early, right)))
        for (missing in listOf(setOf(early), setOf(right), setOf(left, early))) {
            assertFalse(both.holds(emptySet(), missing), "$missing")
        }
    }

    @Test
    fun aHoleOrAnOverlapNamesNoEnding() {
        assertNull(table.of(flags("A"), emptySet()), "he settled nothing")
        val choiceAlone = Ending(EndingId("both"), "Both", listOf(Row(chose = listOf(left))))
        val twice = EndingTable(FINALE, table.endings + choiceAlone)
        assertEquals(listOf("open", "both"), twice.matching(flags("A"), setOf(left)).map { it.id.value })
        assertNull(twice.of(flags("A"), setOf(left)))
        assertEquals("gone", twice.of(flags("A"), setOf(right))?.id?.value)
    }

    @Test
    fun anEmptyRowIsTheOnlyEnding() {
        val one = EndingTable(FINALE, listOf(Ending(EndingId("one"), "One", listOf(Row()))))
        assertEquals("one", one.of(emptySet(), emptySet())?.id?.value)
        assertEquals("one", one.of(flags("A"), setOf(right))?.id?.value)
    }

    @Test
    fun theProofLearnsWhatItHasToWatch() {
        assertEquals(flags("A", "C"), table.flags)
        assertEquals(setOf(left, right), table.chose)
    }

    @Test
    fun whatIsAbsentTakesNoRoom() {
        val one = EndingTable(FINALE, listOf(Ending(EndingId("one"), "One", listOf(Row()))))
        val json = Json.encodeToString(EndingTable.serializer(), one)
        assertEquals("""{"after":$FINALE,"endings":[{"id":"one","name":"One","whenAny":[{}]}]}""", json)
        val full = EndingTable(FINALE, table.endings, epilogue = true, turns = listOf(Turn(FINALE, QUESTION, ROADS)))
        for (value in listOf(one, table, full)) {
            val text = Json.encodeToString(EndingTable.serializer(), value)
            assertEquals(value, Json.decodeFromString(EndingTable.serializer(), text))
        }
    }

    private companion object {
        const val FINALE = 3
        const val QUESTION = 7
        const val LEFT = 0
        const val RIGHT = 1
        const val ROADS = 2
    }
}
