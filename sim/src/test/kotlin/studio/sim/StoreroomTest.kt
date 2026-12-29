package studio.sim

import kotlinx.serialization.json.Json
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.StandingPoint
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WIDE = 100
private const val HOLE = 60

/** What tools/place writes is what the engine reads, field by field. */
internal class StoreroomTest {
    private val room =
        Json.decodeFromString(
            PlaceRef.serializer(),
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/p68/assets/place/storeroom.json")
                .toFile()
                .readText(),
        )

    @Test
    fun theRoomFromTheModelLacksNothingButItsWords() {
        assertEquals(emptyList(), room.faults().filterNot { it.endsWith(": it needs a label") })
        val labels = room.stands.map(StandingPoint::label) + room.things.spots.map(PlaceSpot::label)
        assertTrue(labels.all(String::isEmpty), "Words belong to the binding file")
    }

    @Test
    fun theTapeReadsTheSizesOfTheModel() {
        assertEquals(WIDE, tape("crate-a", "crate-b"))
        assertEquals(HOLE, tape("hatch-a", "hatch-b"))
    }

    private fun tape(
        from: String,
        to: String,
    ): Int {
        val points = room.things.tape.associate { it.id to it.at }
        return room.distance(points.getValue(from), points.getValue(to))
    }
}
