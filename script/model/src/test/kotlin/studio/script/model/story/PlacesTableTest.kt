package studio.script.model.story

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.StructureHash
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.oneRoom
import studio.script.model.scene.twoRooms
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed room.
internal class PlacesTableTest {
    private val header =
        PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Opening", StoryDate(2028, 1, 1), "A header")
    private val plain = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true))).withHashes()
    private val room = PlaceEntry(PinId("P05"), oneRoom)

    private fun with(table: PlaceTable) =
        plain.withTables(emptyMap(), mapOf("places" to PlaceTable.TABLE.encode(table)))

    @Test
    fun placesAndPlansSurviveTheRoadToThePackAndBack() {
        val pack = with(PlaceTable(listOf(room), listOf(twoRooms))).withHashes()
        val back = checkNotNull(EpisodePack.decode(pack.encode()).getOrNull())
        assertEquals(mapOf(oneRoom.id to oneRoom), back.places())
        assertEquals(mapOf(twoRooms.id to twoRooms), back.plans())
        assertEquals(PinId("P05"), back.placeEntries()[oneRoom.id]?.pin)
        assertContentEquals(pack.encode(), back.encode())
        assertEquals(StructureHash.of(plain), StructureHash.of(pack), "a new room restarts no saved game")
    }

    @Test
    fun aPackWithoutPlacesHasNone() {
        assertTrue(plain.places().isEmpty() && plain.plans().isEmpty())
    }

    @Test
    fun oneBrokenPlaceLeavesTheOthers() {
        fun named(
            id: String,
            floors: List<FloorPlan> = oneRoom.floors,
        ) = room.copy(place = PlaceRef(AssetId(id), oneRoom.label, floors, oneRoom.stands, oneRoom.things))
        val unlit = FloorPlan("ground", PlanFrame(0, 0), emptyList())
        val plans = oneRoom.floors + FloorPlan("dark", PlanFrame(0, 0), emptyList())
        val pack =
            with(
                PlaceTable(
                    listOf(named("attic"), named("cellar", listOf(unlit)), named("shed")),
                    plans,
                ),
            )
        assertEquals(setOf("attic", "shed"), pack.placeEntries().keys.mapTo(mutableSetOf()) { it.value })
        assertEquals(setOf(oneRoom.floors.first().id), pack.plans().keys)
    }
}
