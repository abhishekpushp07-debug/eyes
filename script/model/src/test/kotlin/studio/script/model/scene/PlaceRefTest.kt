package studio.script.model.scene

import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.CanonicalJson
import studio.script.model.ir.ImageRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed room.
private fun box(id: String) = ImageRegion(id, "rect", listOf(0.1, 0.1, 0.2, 0.2), id)

@Suppress("MagicNumber") // Fixed room.
private val stand =
    StandingPoint(
        "by-door",
        "By the door",
        RoomPoint("ground", PlanPoint(50, 50), 160),
        45,
        StandPictures(StandPicture(AssetId("room-door"), listOf(box("lamp"), box("sill")))),
    )

@Suppress("MagicNumber") // Fixed room.
private val lamp =
    PlaceSpot("lamp", "Lamp", RoomPoint("ground", PlanPoint(150, 140), 75), 20, SpotOpens.Pin(PinId("e1p1")))

@Suppress("MagicNumber") // Fixed room.
private val sill = TapePoint("sill", "Window sill", RoomPoint("ground", PlanPoint(400, 250), 90))

/** One stand, one thing and one point for the tape. */
internal val oneRoom =
    PlaceRef(AssetId("room"), "A room", listOf(twoRooms), listOf(stand), RoomThings(listOf(lamp), listOf(sill)))

@Suppress("MagicNumber") // Fixed room.
internal class PlaceRefTest {
    private val room = oneRoom
    private val shown = checkNotNull(stand.pictures).still

    @Test
    fun aPlaceSurvivesTheRoadToThePackAndBack() {
        val bytes = CanonicalJson.encode(PlaceRef.serializer(), room)
        assertEquals(room, Json.decodeFromString(PlaceRef.serializer(), bytes.decodeToString()))
        assertEquals(emptyList(), room.faults())
    }

    @Test
    fun theTapeReadsThroughTheAirAndAcrossFloors() {
        val low = RoomPoint("ground", PlanPoint(0, 0), 0)
        assertEquals(700, room.distance(low, RoomPoint("ground", PlanPoint(200, 300), 600)))
        val upstairs = FloorPlan("first", PlanFrame(800, 400, base = 280), emptyList())
        val house = PlaceRef(room.id, room.label, listOf(twoRooms, upstairs), room.stands, room.things)
        assertEquals(380, house.distance(low, RoomPoint("first", PlanPoint(0, 0), 100)))
    }

    @Test
    fun aThingNoStillShowsIsAFaultBecauseWithout3dNobodyCouldTouchIt() {
        val hidden = lamp.copy(id = "drawer")
        val place =
            PlaceRef(room.id, room.label, room.floors, room.stands, RoomThings(listOf(lamp, hidden), listOf(sill)))
        assertEquals(listOf("drawer: no still shows it"), place.faults())
    }

    @Test
    fun everyFaultNamesItsPart() {
        val lost = stand.copy(id = "lamp", eye = RoomPoint("attic", PlanPoint(0, 0), 0), facing = 360, pictures = null)
        val torn =
            stand.copy(pictures = StandPictures(shown, StandPicture(AssetId("room-round"), listOf(box("nobody")))))
        val place = PlaceRef(room.id, room.label, room.floors, listOf(lost, torn), room.things)
        val named = place.faults().map { it.substringBefore(':') }
        assertEquals(listOf("'lamp'", "lamp", "lamp", "lamp", "room-round"), named)
        assertTrue(PlaceRef(room.id, room.label, room.floors, emptyList()).faults().single().startsWith("room:"))
    }

    @Test
    fun aThingOutOfReachOrAboveTheCeilingIsNamed() {
        val high = lamp.at.copy(up = twoRooms.frame.height + 1)
        val outside = "lamp: the point lies outside every floor"
        val broken =
            mapOf(
                lamp.copy(reach = 0) to "lamp: a thing needs a reach",
                lamp.copy(at = high) to outside,
                lamp.copy(at = high.copy(up = -1)) to outside,
                lamp.copy(at = high.copy(up = 0, at = PlanPoint(twoRooms.frame.width + 1, 0))) to outside,
            )
        for ((thing, sentence) in broken) {
            val place = PlaceRef(room.id, room.label, room.floors, room.stands, RoomThings(listOf(thing), listOf(sill)))
            assertEquals(sentence, place.faults().single())
        }
    }

    @Test
    fun aPartWithoutALabelAndAPictureWithTwoMeaningsAreNamed() {
        val things = RoomThings(listOf(lamp.copy(label = " ")), listOf(sill.copy(label = "")))
        val mute = PlaceRef(room.id, "", room.floors, listOf(stand.copy(label = "")), things).faults()
        assertEquals(listOf("room", "lamp", "sill", "by-door").map { "$it: it needs a label" }, mute)
        val typed = PlaceRef(room.id, room.label, room.floors, listOf(stand.copy(id = "b, x)")), room.things).faults()
        assertEquals("'b, x)': a name has letters, digits, - and _", typed.single())
        val again = stand.copy(id = "window", pictures = StandPictures(shown))
        val shared = PlaceRef(room.id, room.label, room.floors, listOf(stand, again), room.things).faults()
        assertEquals("'room-door': a name stands for exactly one thing", shared.single())
        val own = StandPictures(StandPicture(room.id, shown.regions))
        val same = PlaceRef(room.id, room.label, room.floors, listOf(stand.copy(pictures = own)), room.things)
        assertEquals("'room': a name stands for exactly one thing", same.faults().single())
    }
}
