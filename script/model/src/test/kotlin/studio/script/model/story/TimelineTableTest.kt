package studio.script.model.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelineTableTest {
    @Test
    fun everythingComesBackAndDefaultsAreNotWritten() {
        assertEquals(full, read(full.toJson()))
        val bare = TimelineTable(listOf(guard), listOf(TimelineTable.Fact(ROW, guard.id, NOON)))
        assertEquals(bare, read(bare.toJson()))
        assertEquals(setOf("lanes", "facts"), bare.toJson().keys)
        assertEquals(setOf("source", "lane", "at"), ((bare.toJson()["facts"] as JsonArray).single() as JsonObject).keys)
    }

    @Test
    fun aFactIsLaidWithTheOffsetOfItsClock() {
        val clock = full.clocks.single()
        val laid = full.facts.first().laid(clock.offset)
        assertEquals("12:00 11:53 12:05", "${laid.shown.clock} ${laid.at.clock} ${laid.until.clock}")
        assertEquals(LaneFact(ROW, guard.id, NOON, lasts = ROAD, place = HALL, offset = -FAST), laid)
    }

    @Test
    fun aTitleWithoutATableHasNoTimeline() {
        assertNull(TimelineTable.read(emptyMap()))
    }

    @Test
    fun aTableThatDoesNotHoldTogetherIsNoTable() {
        val fact = full.facts.first()
        val broken =
            listOf(
                full.copy(lanes = full.lanes + guard),
                full.copy(lanes = full.lanes + TimelineTable.Lane(LaneId("nobody"))),
                full.copy(lanes = full.lanes + car.copy(LaneId("both"), contact = guard.contact)),
                full.copy(facts = listOf(fact.copy(lane = LaneId("stranger")))),
                full.copy(facts = listOf(fact.copy(clock = "sundial"))),
                full.copy(facts = listOf(fact.copy(lasts = -ROAD))),
                full.copy(ways = listOf(Way(HALL, YARD, minutes = -ROAD))),
                full.copy(ways = listOf(Way(HALL, HALL, minutes = ROAD))),
                full.copy(ways = full.ways + Way(YARD, HALL, minutes = FAST)),
                full.copy(shortest = ROAD - ROAD),
                full.copy(clocks = full.clocks + full.clocks),
            )
        for (table in broken) assertNull(read(table.toJson()), "$table")
        assertNull(read(JsonObject(full.toJson() + ("lanes" to JsonPrimitive("text")))))
        assertNull(read(JsonObject(full.toJson() + ("extra" to JsonPrimitive("text")))))
    }

    private fun read(record: JsonObject) = TimelineTable.read(mapOf(TimelineTable.NAME to record))
}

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
