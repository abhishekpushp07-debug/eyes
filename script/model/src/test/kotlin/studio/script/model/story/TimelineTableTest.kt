package studio.script.model.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class TimelineTableTest {
    @Test
    fun everythingComesBackAndDefaultsAreNotWritten() {
        assertEquals(full, read(json(full)))
        val bare = TimelineTable(listOf(guard), listOf(TimelineTable.Fact(ROW, guard.id, NOON)))
        assertEquals(bare, read(json(bare)))
        assertEquals(setOf("lanes", "facts"), json(bare).keys)
        assertEquals(setOf("source", "lane", "at"), ((json(bare)["facts"] as JsonArray).single() as JsonObject).keys)
    }

    @Test
    fun aFactIsLaidWithTheOffsetOfItsClock() {
        val clock = full.clocks.single()
        val laid = full.facts.first().laid(clock.offset)
        assertEquals("12:00 11:53 12:05", "${laid.shown.clock} ${laid.at.clock} ${laid.until.clock}")
        assertEquals(LaneFact(ROW, guard.id, NOON, lasts = ROAD, place = HALL, offset = -FAST), laid)
    }

    /** The answers stand in the options. A mended minute or place never sends anybody back to the first line. */
    @Test
    fun aMendedNightDoesNotBeginTheEpisodeAgain() {
        val mended = full.copy(facts = full.facts.map { it.copy(place = YARD) })
        val (before, after) = listOf(full, mended).map { packed(json(it)).withHashes().header }
        assertEquals(before.structureHash, after.structureHash)
        assertNotEquals(before.contentHash, after.contentHash)
    }

    @Test
    fun aTitleWithoutATableHasNoTimeline() {
        assertNull(TimelineTable.TABLE.of(pack))
    }

    @Test
    fun aTableThatDoesNotHoldTogetherIsNoTable() {
        val fact = full.facts.first()
        val broken =
            listOf<() -> TimelineTable>(
                { full.copy(lanes = full.lanes + guard) },
                { full.copy(lanes = full.lanes + TimelineTable.Lane(LaneId("nobody"))) },
                { full.copy(lanes = full.lanes + car.copy(LaneId("both"), contact = guard.contact)) },
                { full.copy(facts = listOf(fact.copy(lane = LaneId("stranger")))) },
                { full.copy(facts = listOf(fact.copy(clock = "sundial"))) },
                { full.copy(facts = listOf(fact.copy(lasts = -ROAD))) },
                { full.copy(ways = listOf(Way(HALL, YARD, minutes = -ROAD))) },
                { full.copy(ways = listOf(Way(HALL, HALL, minutes = ROAD))) },
                { full.copy(ways = full.ways + Way(YARD, HALL, minutes = FAST)) },
                { full.copy(shortest = ROAD - ROAD) },
                { full.copy(clocks = full.clocks + full.clocks) },
            )
        for (table in broken) assertFailsWith<IllegalArgumentException> { table() }
        assertNull(read(JsonObject(json(full) + ("lanes" to JsonArray(emptyList())))))
        assertNull(read(JsonObject(json(full) + ("lanes" to JsonPrimitive("text")))))
        assertNull(read(JsonObject(json(full) + ("extra" to JsonPrimitive("text")))))
    }

    private fun json(table: TimelineTable) = TimelineTable.TABLE.encode(table)

    private fun read(record: JsonObject) = TimelineTable.TABLE.of(packed(record))

    private fun packed(record: JsonObject) = pack.withTables(emptyMap(), mapOf(TimelineTable.TABLE.name to record))
}

private val pack =
    EpisodePack(
        PackHeader(
            TitleId("sample"),
            SeasonId("s"),
            FAST,
            "",
            checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull()),
            "",
        ),
        listOf(Op.Lock("End", true)),
        emptyList(),
    )
private const val ROAD = 12
private const val FAST = 7
private const val NOON_MINUTE = 720L
private val HALL = PlaceId("hall")
private val YARD = PlaceId("yard")
private val ROW = LogRowTarget(AssetId("register"), ROAD)
private val NOON = StoryInstant(NOON_MINUTE)
private val guard = TimelineTable.Lane(LaneId("guard"), contact = ContactId("guard"))
private val car = TimelineTable.Lane(LaneId("car"), name = "White car")
private val full =
    TimelineTable(
        lanes = listOf(guard, car),
        facts =
            listOf(
                TimelineTable.Fact(ROW, guard.id, NOON, lasts = ROAD, place = HALL, clock = "gate"),
                TimelineTable.Fact(Target.File(AssetId("receipt")), car.id, NOON),
            ),
        clocks = listOf(TimelineTable.Clock("gate", "Gate register", offset = -FAST, told = Target.Text("fast"))),
        ways = listOf(Way(HALL, YARD, minutes = ROAD)),
        shortest = FAST,
    )
