package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.Papers
import studio.script.model.story.Held
import studio.script.model.story.gaps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The books of the two fixtures against their own scripts: every line they name is there, and the papers say what is meant. */
internal class BookFixturesTest {
    @Test
    fun theWatchersOfBothTitlesAreFound() {
        assertEquals(listOf("laptop", "card", "tablet"), BookTitle("p53").watch.map { it.rule.id })
        val windows = BookTitle("p61").watch
        assertEquals(listOf("bea", "ivo").map(::ContactId), windows.map { it.rule.through })
        assertEquals(
            windows.map { it.rule.through.value },
            windows.flatMap { row ->
                row.rule.threads.map { it.value }
            },
        )
    }

    @Test
    fun everyFactIsToldBeforeSomebodyActsOnIt() {
        val book = BookTitle("p61").ledger
        assertEquals(listOf("meeting", "kiln", "coat", "window"), book.facts.map { it.id.value })
        assertEquals(listOf("kiln"), book.facts.filter { it.lie }.map { it.id.value })
        for (act in book.acts) assertEquals(true, book.told.any { it.fact == act.fact && it.at <= act.at }, "${act.at}")
    }

    @Test
    fun theBagIsAloneOnceAndTheGateIsEmptyInAnotherHourInEachWorld() {
        val title = BookTitle("p61")
        val rows = title.papers()
        assertEquals(listOf("11:30" to "12:45"), rows.alone("bag 31", "HEARD"))
        assertEquals(listOf("11:30" to "12:45"), rows.alone("bag 31", "UNHEARD"))
        assertEquals(listOf("01:00" to "02:00"), rows.alone("the harbour gate", "HEARD"))
        assertEquals(listOf("04:00" to "05:00"), rows.alone("the harbour gate", "UNHEARD"))
    }

    private fun List<Held>.alone(
        thing: String,
        world: String,
    ): List<Pair<String, String>> =
        gaps(thing, setOf(FlagId(world))).map { it.from.clock.format() to it.until.clock.format() }

    private fun BookTitle.papers(): List<Held> {
        val papers = Papers(source.cast, source.fileDeclarations().getOrNull(), season)
        return ledger.papers.flatMap { paper ->
            val lines = papers.read(paper)
            assertNotNull(lines.getOrNull(), lines.toString()).mapNotNull { it.held }
        }
    }
}
