package studio.script.model.story

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Op numbers of a made-up episode.
internal class WatchTest {
    private val clerk = ContactId("clerk")
    private val porter = ContactId("porter")
    private val me = ContactId("me")
    private val hall = ThreadId("hall")
    private val yard = ThreadId("yard")
    private val cut = FlagId("CUT")
    private val open = FlagExpr(listOf(FlagExpr.Term(cut, negated = true)))
    private val laptop = WatchRule("laptop", clerk, me, setOf(hall), WatchWay.LINKED, from = 10, given = open)
    private val visit = WatchRule("visit", porter, me, setOf(hall, yard), WatchWay.IN_HAND, from = 12, until = 20)
    private val table = WatchTable(listOf(laptop, visit))

    @Test
    fun aWindowReadsFromItsFirstOpToTheOneBeforeItsLast() {
        val readers = listOf(9, 10, 12, 19, 20).associateWith { table.readersOf(hall, it) }
        val both = setOf(clerk, porter)
        assertEquals(mapOf(9 to setOf(), 10 to setOf(clerk), 12 to both, 19 to both, 20 to setOf(clerk)), readers)
        assertEquals(setOf(porter), table.readersOf(yard, 15), "the second conversation is not on the laptop")
    }

    @Test
    fun theAnswerThatCutsTheLinkClosesItsWindowOnly() {
        assertEquals(setOf(porter), table.readersOf(hall, 15, setOf(cut)))
        assertEquals(emptySet(), table.readersOf(hall, 25, setOf(cut)))
    }

    @Test
    fun aWatchThatBeganEarlierIsOpenFromTheFirstOp() {
        val old = WatchTable(listOf(WatchRule("old", porter, clerk, setOf(yard), WatchWay.GRANTED)))
        assertEquals(setOf(porter), old.readersOf(yard, 0))
    }

    @Test
    fun theTableKeepsItsWordsOnTheWayThroughThePack() {
        val bytes = CanonicalJson.encode(WatchTable.serializer(), table)
        val rule =
            """{"from":10,"given":"-CUT","id":"laptop","reader":"clerk","threads":["hall"],""" +
                """"through":"me","way":"linked"}"""
        assertEquals(rule, bytes.decodeToString().substringAfter('[').substringBefore(",{"))
        assertEquals(
            table,
            kotlinx.serialization.json.Json
                .decodeFromString(WatchTable.serializer(), bytes.decodeToString()),
        )
    }
}
