package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.compiler.check.LedgerReading
import studio.script.model.story.DeviceNames
import studio.script.model.story.Held
import studio.script.model.story.LedgerBook
import studio.script.model.story.LedgerTable
import studio.script.model.story.StoryTable
import studio.script.model.story.WatchTable
import studio.script.model.story.gaps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The books of the two fixtures against their own scripts, and what of them reaches a pack. */
internal class BookFixturesTest {
    private val two = BookTitle("p61")

    private fun <T : Any> BookTitle.tables(table: StoryTable<T>): List<T?> = checked.episodes.map { table.of(it.pack) }

    @Test
    fun theWatchersOfBothTitlesReachTheirPacks() {
        val one = BookTitle("p53")
        val rules = one.tables(WatchTable.TABLE).map { table -> table?.rules?.map { it.id } }
        assertEquals(listOf("laptop", "card", "tablet"), rules.first())
        assertEquals(
            setOf("card", "tablet"),
            one
                .tables(DeviceNames.TABLE)
                .first()
                ?.device
                ?.keys,
        )
        val windows = two.tables(WatchTable.TABLE).filterNotNull().flatMap { it.rules }
        assertEquals(setOf("bea", "ivo").map(::ContactId).toSet(), windows.map { it.through }.toSet())
        for (rule in windows) assertEquals(setOf(rule.through.value), rule.threads.map { it.value }.toSet())
    }

    @Test
    fun aPackKnowsWhereThePaperHangsButNoFactAndNoHour() {
        val tables = two.tables(LedgerTable.TABLE)
        val pins = tables.map { table -> table?.labels?.map { it.pin } }
        assertEquals(listOf(emptyList(), listOf(PinId("P01")), listOf(PinId("P01"))), pins)
        val book = assertNotNull(two.input.books.of(LedgerBook.TABLE)).value
        assertEquals(listOf("meeting", "kiln", "coat", "window"), book.fact.map { it.id.value })
        assertEquals(listOf("kiln"), book.fact.filter { it.lie }.map { it.id.value })
        for (episode in two.checked.episodes) {
            val packed = episode.pack.run { "$direction$tables" }
            for (fact in book.fact) assertEquals(false, fact.words in packed, fact.words)
        }
    }

    /** The paper goes on with the thing it hangs on. A pack of an earlier evening that knew it would give it away. */
    @Test
    fun aPaperOfTheLedgerGoesIntoEveryLaterPackAndIntoNoEarlierOne() {
        val packs = two.checked.episodes.map { it.pack }
        val papers = packs.map { pack -> pack.direction.keys.filter { it.startsWith("log.") } }
        assertEquals(listOf(emptyList(), listOf("log.bag-31"), listOf("log.gate-book", "log.s1.2.bag-31")), papers)
        val (_, second, third) = packs
        assertEquals(second.direction["log.bag-31"], third.direction["log.s1.2.bag-31"])
    }

    /** A writer who mends a window or a row of the ledger must not take a running evening away from anybody. */
    @Test
    fun aMendedBookLeavesARunningEveningAlone() {
        for (episode in listOf(BookTitle("p53"), two).flatMap { it.checked.episodes }) {
            val shape = episode.pack.tables.keys
            assertEquals(emptySet(), shape intersect setOf(WatchTable.NAME, LedgerTable.NAME), episode.pack.header.name)
        }
    }

    @Test
    fun theBagIsAloneOnceAndTheGateIsEmptyInAnotherHourInEachWorld() {
        val book = assertNotNull(two.input.books.of(LedgerBook.TABLE))
        val rows = LedgerReading(two.input, book).read()
        val held = assertNotNull(rows.getOrNull(), rows.toString()).held
        assertEquals(listOf("11:30" to "12:45"), held.alone("bag 31", "HEARD"))
        assertEquals(listOf("11:30" to "12:45"), held.alone("bag 31", "UNHEARD"))
        assertEquals(listOf("01:00" to "02:00"), held.alone("the harbour gate", "HEARD"))
        assertEquals(listOf("04:00" to "05:00"), held.alone("the harbour gate", "UNHEARD"))
    }

    private fun List<Held>.alone(
        thing: String,
        world: String,
    ): List<Pair<String, String>> =
        gaps(thing, setOf(FlagId(world))).map { it.from.clock.format() to it.until.clock.format() }
}
