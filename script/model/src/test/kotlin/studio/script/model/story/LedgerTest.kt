package studio.script.model.story

import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Minutes and op numbers of a made-up episode.
internal class LedgerTest {
    private val clerk = ContactId("clerk")
    private val porter = ContactId("porter")

    private fun held(
        by: ContactId,
        from: Long,
        until: Long?,
        thing: String = "key",
    ) = Held(thing, by, StoryInstant(from), until?.let(::StoryInstant))

    private fun gap(
        from: Long,
        until: Long,
    ) = Unheld("key", StoryInstant(from), StoryInstant(until))

    @Test
    fun minutesNobodyAnswersForAreFoundInAnyOrderOfTheRows() {
        val rows = listOf(held(porter, 1_500, null), held(clerk, 600, 1_430), held(porter, 0, 480))
        assertEquals(listOf(gap(480, 600), gap(1_430, 1_500)), rows.gaps("key"), "the second one runs past midnight")
    }

    @Test
    fun overlappingHandsLeaveNoGapAndAShortRowInsideALongOneOpensNone() {
        val rows =
            listOf(held(clerk, 0, 100), held(porter, 10, 20), held(porter, 100, 200), held(clerk, 500, 501, "cup"))
        assertEquals(emptyList(), rows.gaps("key"))
        assertEquals(emptyList(), rows.gaps("cup"))
        assertEquals(emptyList(), rows.gaps("nothing"))
    }

    @Test
    fun aThingThatIsStillHeldHasNoGapAfterIt() {
        assertEquals(emptyList(), listOf(held(clerk, 0, null), held(porter, 50, 60)).gaps("key"))
    }

    @Test
    fun aHandThatTookItInOneWorldLeavesTheGapInTheOther() {
        val lent = FlagId("LENT")
        val given = held(porter, 100, 200).copy(given = FlagExpr(listOf(FlagExpr.Term(lent, negated = false))))
        val rows = listOf(held(clerk, 0, 100), given, held(clerk, 200, null))
        assertEquals(emptyList(), rows.gaps("key", setOf(lent)))
        assertEquals(listOf(gap(100, 200)), rows.gaps("key"))
    }

    @Test
    fun theTableKeepsItsWordsOnTheWayThroughThePack() {
        val spoken = Told(FactId("door"), porter, "a", at = 4, by = clerk)
        val read = Told(FactId("door"), clerk, "b", at = 9, option = 1, on = ThreadId("hall"), watch = "laptop")
        val table = LedgerTable(listOf(spoken, read), listOf(Label(PinId("P02"), AssetId("bag"))))
        assertEquals(table, Json.decodeFromString(LedgerTable.serializer(), table.text()))
        assertEquals(
            """{"at":4,"by":"clerk","fact":"door","to":"porter","wording":"a"}""",
            table.text().substringAfter("told\":[").substringBefore(",{"),
        )
    }

    /** Whoever opens a pack finds papers and messages. A new field has to be weighed before it may stand here. */
    @Test
    fun noHourWithoutAHandAndNoLieTravels() {
        val told = Told(FactId("door"), porter, "a", 4, 1, FlagExpr(emptyList()), clerk, ThreadId("hall"), "laptop")
        val leak = LeakRow(at = 9, FactId("door"), listOf(7, 8))
        val table = LedgerTable(listOf(told), listOf(Label(PinId("P02"), AssetId("bag"))), listOf(leak))
        val keys = Regex("\"([a-z]+)\":").findAll(table.text()).map { it.groupValues[1] }.toSet()
        val message = setOf("at", "by", "fact", "given", "on", "option", "to", "watch", "wording")
        assertEquals(message + setOf("told", "labels", "pin", "file", "leaks", "came"), keys)
        assertEquals("""{"labels":[],"leaks":[],"told":[]}""", LedgerTable().text())
    }

    private fun LedgerTable.text() = CanonicalJson.encode(LedgerTable.serializer(), this).decodeToString()
}
