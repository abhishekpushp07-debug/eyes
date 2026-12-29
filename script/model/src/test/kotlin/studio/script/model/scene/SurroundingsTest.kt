package studio.script.model.scene

import studio.kernel.AssetId
import studio.script.model.ir.ImageRegion
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Fixed room.
internal class SurroundingsTest {
    private val middle = RoomPoint("ground", PlanPoint(200, 200), 160)
    private val points =
        mapOf(
            "north" to RoomPoint("ground", PlanPoint(200, 300), 160),
            "far-north" to RoomPoint("ground", PlanPoint(200, 390), 160),
            "east" to RoomPoint("ground", PlanPoint(300, 200), 20),
            "south" to RoomPoint("ground", PlanPoint(200, 100), 250),
            "west" to RoomPoint("loft", PlanPoint(100, 200), 0),
            "hidden" to RoomPoint("ground", PlanPoint(210, 210), 100),
        )
    private val still = picture("still", "north", "far-north")
    private val round = picture("round", "north", "far-north", "east", "south", "west")

    private fun picture(
        name: String,
        vararg shown: String,
    ) = StandPicture(AssetId(name), shown.map { ImageRegion(it, "rect", listOf(0.1, 0.1, 0.2, 0.2), it) })

    private fun stand(
        facing: Int,
        pictures: StandPictures? = StandPictures(still, round),
    ) = StandingPoint("stand", "Here", middle, facing, pictures)

    private fun room(stand: StandingPoint) =
        PlaceRef(
            AssetId("room"),
            "A room",
            listOf(twoRooms, FloorPlan("loft", PlanFrame(800, 400, base = 280), emptyList())),
            listOf(stand),
            RoomThings(points.map { (id, at) -> PlaceSpot(id, id, at, 20) }),
        )

    private fun around(stand: StandingPoint) = room(stand).around(stand)

    @Test
    fun itGoesRoundFromAheadToTheRightWithTheNearestThingFirst() {
        val said = around(stand(0))
        assertEquals(listOf("north", "far-north", "east", "south", "west"), said.map(Around::id))
        assertEquals(listOf(Side.AHEAD, Side.AHEAD, Side.RIGHT, Side.BEHIND, Side.LEFT), said.map(Around::side))
        assertEquals(listOf(Level.EVEN, Level.EVEN, Level.DOWN, Level.UP, Level.UP), said.map(Around::level))
        assertEquals(listOf(100, 190, 172, 135, 156), said.map(Around::away))
    }

    @Test
    fun turningRoundChangesTheSidesAndNothingElse() {
        val turned = around(stand(270)).associate { it.id to it.side }
        assertEquals(Side.AHEAD, turned["west"])
        assertEquals(Side.RIGHT, turned["north"])
        assertEquals(Side.BEHIND, turned["east"])
        assertEquals(Side.LEFT, turned["south"])
    }

    @Test
    fun whatHangsRightAboveHasNoSideAndComesLast() {
        val above = around(stand(0).copy(eye = middle.copy(at = PlanPoint(200, 110))))
        assertEquals("south", above.last().id)
        assertEquals(null, above.last().side)
        assertEquals(Level.UP, above.last().level)
    }

    @Test
    fun whatNoPictureOfThisStandShowsIsNotTold() {
        assertEquals(emptyList(), around(stand(0)).filter { it.id == "hidden" })
        assertEquals(listOf("north", "far-north"), around(stand(0, StandPictures(still))).map(Around::id))
        assertEquals(emptyList(), around(stand(0, null)))
    }
}
