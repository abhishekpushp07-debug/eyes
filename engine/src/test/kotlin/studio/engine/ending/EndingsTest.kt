package studio.engine.ending

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.world.SeasonState
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Ending
import studio.script.model.story.EndingTable.Row
import studio.script.model.story.EndingTable.Settled
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class EndingsTest {
    private val season = Seasons("p72")
    private val roads = (FIRST_SEED..ROADS).map { season.play(it).season }
    private val reply = Settled(FIRST, FIRST_REPLY, YES)

    private fun row(
        flags: String,
        vararg chose: Settled,
    ) = Row(checkNotNull(FlagExpr.parse(flags).getOrNull()), chose.asList())

    private fun table(vararg endings: Ending) = EndingTable(season.episodes.last, endings.asList())

    /** Both ask for the same thing in two ways: the flag that his first reply sets, and the reply itself. */
    private val byFlag =
        table(
            Ending(EndingId("back"), "Back on Monday", listOf(row("QUIET+SHOP"))),
            Ending(EndingId("hushed"), "Nobody asks", listOf(row("QUIET-SHOP"))),
            Ending(EndingId("told"), "You could have said so", listOf(row("-QUIET"))),
        )
    private val byChoice =
        table(
            Ending(EndingId("back"), "Back on Monday", listOf(row("SHOP", reply))),
            Ending(EndingId("hushed"), "Nobody asks", listOf(row("-SHOP", reply))),
            Ending(EndingId("told"), "You could have said so", listOf(Row(chose = listOf(reply.copy(option = NO))))),
        )

    /** Read the season again without the table: the flags of the last night, by hand. */
    private fun SeasonState.byHand(): String {
        val flags = results.last().carry.flags
        return when {
            FlagId("QUIET") !in flags -> "told"
            FlagId("SHOP") in flags -> "back"
            else -> "hushed"
        }
    }

    @Test
    fun everyRoadHasTheEndingItsFactsLeadTo() {
        val seen =
            roads.map { road ->
                assertEquals(road.byHand(), byFlag.reached(road)?.id?.value)
                assertEquals(road.byHand(), byChoice.reached(road)?.id?.value)
                road.byHand()
            }
        assertEquals(setOf("back", "hushed", "told"), seen.toSet())
    }

    @Test
    fun beforeTheLastEpisodeIsOverThereIsNoEnding() {
        for (road in roads) {
            for (episode in road.results.indices) {
                assertNull(byFlag.reached(SeasonState(road.results.take(episode).toPersistentList())))
            }
        }
    }

    /** What he does in the epilogue may set new facts, but his ending was over before it began. */
    @Test
    fun nothingAfterTheEndChangesTheEnding() {
        val short = EndingTable(season.episodes.last.dec(), byFlag.endings)
        val turned = FlagId("QUIET")
        for (road in roads) {
            val before = assertNotNull(short.reached(road))
            val last = road.results.last()
            val flags =
                if (turned in
                    last.carry.flags
                ) {
                    last.carry.flags.removing(turned)
                } else {
                    last.carry.flags.adding(turned)
                }
            val changed = last.copy(carry = last.carry.copy(flags = flags))
            assertEquals(before, short.reached(SeasonState(road.results.replacingAt(road.results.lastIndex, changed))))
        }
    }

    @Test
    fun aCorrectedTableCorrectsAnOldSaveAndAnUnsoundOneNamesNothing() {
        val road = roads.first { it.byHand() == "told" }
        val renamed = table(Ending(EndingId("told"), "Said too late", listOf(row("-QUIET"))))
        assertEquals("Said too late", renamed.reached(road)?.name)
        assertNull(table(Ending(EndingId("back"), "Back", listOf(row("QUIET")))).reached(road))
        val twice = EndingTable(byFlag.after, byFlag.endings + Ending(EndingId("all"), "All", listOf(Row())))
        assertNull(twice.reached(road))
    }

    private companion object {
        const val FIRST_SEED = 1L
        const val ROADS = 24L
        const val FIRST = 1
        const val FIRST_REPLY = 0
        const val YES = 0
        const val NO = 1
    }
}
