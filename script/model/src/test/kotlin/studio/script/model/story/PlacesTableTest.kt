package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.oneRoom
import studio.script.model.scene.twoRooms
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed room.
internal class PlacesTableTest {
    private val header =
        PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Opening", StoryDate(2028, 1, 1), "A header")
    private val plain = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true))).withHashes()
    private val room = PlaceEntry(PinId("P05"), oneRoom)

    private fun named(id: String): PlaceEntry = room.copy(place = with(oneRoom) { copyOf(id, floors) })

    private fun copyOf(
        id: String,
        floors: List<FloorPlan>,
    ) = with(oneRoom) { PlaceRef(AssetId(id), label, floors, stands, things) }

    @Test
    fun placesAndPlansSurviveTheRoadToThePackAndBack() {
        val pack = plain.withTables(storyTables(listOf(room), listOf(twoRooms)))
        val back = checkNotNull(EpisodePack.decode(pack.encode()).getOrNull())
        assertEquals(mapOf(oneRoom.id to oneRoom), back.places())
        assertEquals(mapOf(twoRooms.id to twoRooms), back.plans())
        val entries = back.placeEntries()
        assertEquals(PinId("P05"), entries.getOrNull()?.get(oneRoom.id)?.pin)
        assertEquals(emptyList(), entries.problemsOrEmpty())
        assertContentEquals(pack.encode(), back.encode())
    }

    @Test
    fun aPackWithoutPlacesKeepsItsBytes() {
        assertContentEquals(plain.encode(), plain.withTables(storyTables(emptyList(), emptyList())).encode())
        assertTrue(plain.places().isEmpty() && plain.plans().isEmpty())
    }

    @Test
    fun oneBrokenPlaceLeavesTheOthersAndIsNamed() {
        val torn = JsonObject(mapOf("pin" to JsonPrimitive("P05"), "place" to JsonPrimitive("gone")))
        val unlit = room.copy(place = copyOf("cellar", listOf(FloorPlan("ground", PlanFrame(0, 0), emptyList()))))
        val whole = storyTables(listOf(named("attic"), unlit, named("shed")), emptyList()).getValue("places")
        for (row in listOf(whole["cellar"], torn, whole["shed"])) {
            val table = JsonObject(whole + ("cellar" to checkNotNull(row)))
            val found = plain.withTables(mapOf("places" to table)).placeEntries()
            assertEquals(
                setOf("attic", "shed"),
                found
                    .getOrNull()
                    ?.keys
                    ?.map(AssetId::value)
                    ?.toSet(),
            )
            assertContains(found.problemsOrEmpty().single().message, "places.cellar")
        }
    }
}
