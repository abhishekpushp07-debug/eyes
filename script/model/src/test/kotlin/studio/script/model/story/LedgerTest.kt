package studio.script.model.story

import kotlinx.serialization.json.Json
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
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
        val table = LedgerTable(listOf(spoken, read), listOf(held(clerk, 0, 5)), emptyList())
        val text = CanonicalJson.encode(LedgerTable.serializer(), table).decodeToString()
        assertEquals(table, Json.decodeFromString(LedgerTable.serializer(), text))
        assertEquals(
            """{"at":4,"by":"clerk","fact":"door","to":"porter","wording":"a"}""",
            text.substringAfter("told\":[").substringBefore(",{"),
        )
    }

    @Test
    fun whoActedIsWrittenOnlyWhereSomebodyDid() {
        fun text(table: LedgerTable) = CanonicalJson.encode(LedgerTable.serializer(), table).decodeToString()
        assertEquals("""{"held":[],"told":[],"watched":[]}""", text(LedgerTable()))
        val table = LedgerTable(acted = listOf(Acted(FactId("door"), porter, at = 12)))
        assertEquals(
            """{"acted":[{"at":12,"fact":"door","who":"porter"}],"held":[],"told":[],"watched":[]}""",
            text(table),
        )
        assertEquals(table, Json.decodeFromString(LedgerTable.serializer(), text(table)))
    }
}
