package studio.script.model.scene

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two rooms side by side, four metres deep. The wall between them has a door and a small window. */
@Suppress("MagicNumber") // Fixed drawing.
internal val twoRooms =
    FloorPlan(
        "ground",
        PlanFrame(width = 800, depth = 400, north = 90),
        listOf(
            PlanWall("south", PlanPoint(0, 0), PlanPoint(800, 0)),
            PlanWall(
                "middle",
                PlanPoint(400, 0),
                PlanPoint(400, 400),
                listOf(
                    PlanOpening("door", OpeningKind.DOOR, "Door", start = 50, width = 90),
                    PlanOpening("hatch", OpeningKind.WINDOW, "Hatch", start = 250, width = 60),
                ),
            ),
        ),
        listOf(PlanArea("left", "Left room", corners(0, 0, 400, 0, 400, 400, 0, 400))),
        listOf(
            PlanMark("table", MarkKind.THING, "Table", corners(100, 100, 200, 100, 200, 180, 100, 180)),
            PlanMark("eye", MarkKind.CAMERA, "Camera", corners(100, 280), PlanLook(90, 60, 500)),
        ),
    )

@Suppress("MagicNumber") // Two numbers are one corner.
internal fun corners(vararg numbers: Int): List<PlanPoint> = numbers.toList().chunked(2) { (x, y) -> PlanPoint(x, y) }

@Suppress("MagicNumber") // Fixed drawing.
internal class FloorPlanTest {
    @Test
    fun aPlanSurvivesTheRoadToThePackAndBack() {
        val list = ListSerializer(FloorPlan.serializer())
        val bytes = CanonicalJson.encode(list, listOf(twoRooms))
        val back = Json.decodeFromString(list, bytes.decodeToString())
        assertEquals(listOf(twoRooms), back)
        assertContentEquals(bytes, CanonicalJson.encode(list, back))
        assertEquals(emptyList(), twoRooms.faults())
    }

    @Test
    fun distancesAnglesAndMiddlesAreWholeNumbers() {
        assertEquals(500, PlanPoint(0, 0).distanceTo(PlanPoint(300, 400)))
        assertEquals(141, PlanPoint(0, 0).distanceTo(PlanPoint(100, 100)))
        val centre = PlanPoint(100, 100)
        val around = corners(100, 200, 200, 200, 200, 100, 100, 0, 0, 100)
        assertEquals(listOf(0, 45, 90, 180, 270), around.map(centre::directionTo))
        assertEquals(listOf(0, 270), listOf(90, 0).map(twoRooms::bearing))
        assertEquals(PlanPoint(150, 140), twoRooms.marks.first().at)
    }

    @Test
    fun wallsBlockAndOpeningsLetTheViewThrough() {
        val left = PlanPoint(100, 280)
        assertTrue(twoRooms.sees(left, PlanPoint(700, 280)), "through the hatch")
        assertFalse(twoRooms.sees(PlanPoint(100, 200), PlanPoint(700, 200)), "through the wall")
        val low = PlanPoint(100, 90) to PlanPoint(700, 90)
        assertFalse(twoRooms.sees(low.first, low.second), "through a shut door")
        assertTrue(twoRooms.sees(low.first, low.second, setOf("door")), "through an open door")
        assertTrue(twoRooms.sees(left, PlanPoint(400, 200)), "at a thing on the wall itself")
        assertFalse(twoRooms.sees(left, PlanPoint(401, 200)), "at a thing behind that wall")
    }

    @Test
    fun aWallBlocksAlongItsLengthOnlyWhenItStandsBetween() {
        val short = PlanWall("w", PlanPoint(100, 50), PlanPoint(100, 200))
        val plan = FloorPlan("g", PlanFrame(400, 400), listOf(short))
        assertFalse(plan.sees(PlanPoint(100, 10), PlanPoint(100, 390)), "through its length")
        assertFalse(plan.sees(PlanPoint(100, 390), PlanPoint(100, 10)), "and back")
        assertTrue(plan.sees(PlanPoint(100, 210), PlanPoint(100, 390)), "in line with it and beyond")
        assertTrue(plan.sees(PlanPoint(60, 10), PlanPoint(60, 390)), "along it, but beside it")
        assertTrue(twoRooms.sees(PlanPoint(100, 0), PlanPoint(300, 0)), "a camera and a thing on one outer wall")
    }

    @Test
    fun anOpeningWithoutAnEndOverlapsWhatStandsBehindIt() {
        val gaps =
            listOf(
                PlanOpening("a", OpeningKind.GAP, "A", 10, Int.MAX_VALUE),
                PlanOpening("b", OpeningKind.GAP, "B", 20, 10),
            )
        val wall = PlanWall("w", PlanPoint(0, 0), PlanPoint(100, 0), gaps)
        val faults = FloorPlan("g", PlanFrame(100, 100), listOf(wall)).faults()
        assertEquals(listOf("a: the opening does not fit into w", "b: the opening overlaps a"), faults)
    }

    @Test
    fun aCameraSeesOnlyInsideItsWidthAndItsReach() {
        val eye = twoRooms.marks.last()
        val look = checkNotNull(eye.look)
        assertTrue(twoRooms.sees(eye.at, look, PlanPoint(600, 280)))
        assertFalse(twoRooms.sees(eye.at, look, PlanPoint(601, 280)), "one centimetre too far")
        assertFalse(twoRooms.sees(eye.at, look, PlanPoint(110, 390)), "beside it")
        assertTrue(twoRooms.sees(eye.at, PlanLook(350, 60), PlanPoint(110, 390)), "across the top of the drawing")
        assertTrue(twoRooms.sees(eye.at, PlanLook(180, 60), eye.at), "its own spot")
    }

    @Test
    fun everyFaultNamesItsPart() {
        val broken =
            FloorPlan(
                "ground",
                PlanFrame(width = 100, depth = 100, north = 360),
                listOf(
                    PlanWall("dot", PlanPoint(5, 5), PlanPoint(5, 5)),
                    PlanWall(
                        "long",
                        PlanPoint(0, 0),
                        PlanPoint(100, 0),
                        listOf(
                            PlanOpening("a", OpeningKind.GAP, "A", 10, 50),
                            PlanOpening("b", OpeningKind.GAP, "B", 40, 20),
                            PlanOpening("c", OpeningKind.GAP, "C", 90, 20),
                            PlanOpening("e", OpeningKind.GAP, "", Int.MAX_VALUE, 20),
                        ),
                    ),
                ),
                listOf(PlanArea("strip", "Strip", corners(0, 0, 101, 0))),
                listOf(
                    PlanMark("a", MarkKind.SEAT, "Seat", corners(1, 1, 2, 2)),
                    PlanMark("d", MarkKind.CAMERA, "D", corners(1, 1), PlanLook(0, 0)),
                    PlanMark("f", MarkKind.THING, "F", corners()),
                ),
            )
        val named = broken.faults().map { it.substringBefore(':') }.sorted()
        val expected = listOf("'a'", "a", "b", "c", "d", "dot", "e", "e", "f", "ground", "strip", "strip")
        assertEquals(expected, named)
        assertEquals(PlanPoint(0, 0), broken.marks.last().at)
    }
}
