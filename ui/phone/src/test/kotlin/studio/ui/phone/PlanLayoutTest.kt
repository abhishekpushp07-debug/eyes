package studio.ui.phone

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.MarkKind
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanArea
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanMark
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.ui.phone.plan.PlanLayout
import studio.ui.phone.plan.PlanPin
import studio.ui.phone.plan.PlanSign
import studio.ui.phone.plan.PlanSigns
import studio.ui.phone.plan.PlanSizes
import studio.ui.phone.plan.farthest
import studio.ui.phone.plan.pins
import studio.ui.phone.plan.rulerFor
import kotlin.math.abs
import kotlin.random.Random

/** Plans in centimetres, pictures in pixels at two pixels for one dp. */
@Suppress("MagicNumber") // Sizes of plans and pictures.
internal class PlanLayoutTest {
    private val pictures = listOf(Size(720f, 640f), Size(720f, 1520f), Size(1600f, 720f), Size(300f, 200f))

    @Test
    fun centimetresToPixelsAndBack() {
        val frames =
            listOf(520 to 380, 90 to 2000, 3000 to 1800, 100 to 100).map { (width, depth) ->
                PlanFrame(width, depth)
            }
        for (layout in frames.flatMap { frame -> pictures.map { PlanLayout(frame, it, band = 60f) } }) {
            for (step in 0..3000 step 7) {
                val point = PlanPoint(step, 3000 - step)
                val back = layout.toPlan(layout.toPicture(point))
                assertTrue("$point gives $back", abs(back.x - point.x) <= 1 && abs(back.y - point.y) <= 1)
            }
        }
    }

    @Test
    fun theTopOfThePlanIsUpAndTheMarginIsThatOfTheCamera() {
        val layout = PlanLayout(PlanFrame(520, 380), Size(720f, 1520f), band = 60f)
        assertEquals(720f * 0.06f, layout.floor.left, 0.01f)
        assertEquals(760f, layout.floor.center.y, 0.01f)
        assertTrue(layout.toPicture(PlanPoint(0, 380)).y < layout.toPicture(PlanPoint(0, 0)).y)
        assertTrue(PlanLayout(PlanFrame(520, 380), Size(720f, 400f), band = 60f).floor.top >= 59.9f)
    }

    @Test
    fun theRulerIsRoundAndBetweenAFifthAndAHalf() {
        for (width in 5..20_000) {
            val ruler = rulerFor(width)
            assertTrue("$ruler of $width", ruler * 5 >= width && ruler * 2 <= width)
            assertTrue("$ruler", "$ruler".trimEnd('0') in listOf("1", "2", "5"))
        }
    }

    @Test
    fun namesNeverLieOnEachOtherOrOnASign() {
        val random = Random(68)
        var written = 0
        repeat(300) { round ->
            val signs = crowd(random, count = 4 + round % 20, picture = pictures[round % pictures.size])
            val boxes = signs.labels.map { it.box }
            for ((index, box) in boxes.withIndex()) {
                assertTrue(
                    box.left >= 0 && box.top >= 0 && box.right <= signs.layout.size.width &&
                        box.bottom <= signs.layout.size.height,
                )
                assertTrue(boxes.drop(index + 1).none(box::overlaps))
                assertFalse(box.overlaps(signs.north) || box.overlaps(signs.ruler))
                assertTrue(signs.pins.none { it.pin.sign != PlanSign.Tape && box.overlaps(Rect(it.centre, 20f)) })
            }
            assertFalse(signs.labels.any { it.text.startsWith("Pin") && crosses(it.box, signs) })
            written += boxes.size
        }
        assertTrue("$written", written > 1500)
    }

    @Test
    fun aNumberGoesWithoutItsNameRatherThanAcrossALine() {
        fun written(name: String): Boolean {
            val walls = listOf(100, 160).map { PlanWall("wall$it", PlanPoint(it, 0), PlanPoint(it, 400)) }
            val lamp = PlanPin("lamp", name, PlanPoint(130, 200), PlanSign.Thing(1))
            return PlanSigns(
                FloorPlan("plan", PlanFrame(400, 400), walls),
                listOf(lamp),
                sizes,
                pictures.first(),
            ).labels.isNotEmpty()
        }
        assertTrue(written("Lamp"))
        assertFalse(written("Lamp in the corridor"))
    }

    @Test
    fun aThingOnAWallHasItsNameBesideTheWallAndNotAcrossIt() {
        val corners = listOf(0 to 0, 400 to 0, 400 to 400, 0 to 400).map { (x, y) -> PlanPoint(x, y) }
        val walls = corners.indices.map { PlanWall("wall$it", corners[it], corners[(it + 1) % 4]) }
        for (x in listOf(1, 398)) {
            val thin =
                listOf(x to 160, x + 1 to 160, x + 1 to 240, x to 240).map { (east, north) ->
                    PlanPoint(east, north)
                }
            val board = PlanMark("board", MarkKind.THING, "Board", thin)
            // The tape holds right before it, so that the name cannot stand there.
            val tape =
                List(5) {
                    PlanPin("$it", "", PlanPoint(if (x < 200) 30 else 370, 170 + it * 15), PlanSign.Tape)
                }
            val plan = FloorPlan("plan", PlanFrame(400, 400), walls, marks = listOf(board))
            val signs = PlanSigns(plan, tape, sizes, Size(720f, 1520f))
            val name = signs.labels.single().box
            val wall = signs.layout.toPicture(PlanPoint(if (x < 200) 0 else 400, 0)).x
            assertFalse("$name crosses $wall", name.left < wall && wall < name.right)
        }
    }

    @Test
    fun noNameRunsAcrossTheEdgeOfAThingOrThroughAWall() {
        for (floor in StoreRoom.place.floors) {
            for (picture in pictures) for (large in listOf(1f, 1.5f, 2f)) uncut(floor, picture, large)
            // What is left out is said at a touch. On a phone most things have room for their names.
            val written = signsOf(floor, Size(720f, 1520f), 1f).labels.map { it.text }
            assertTrue("$written", written.size >= floor.marks.size * 3 / 4)
        }
    }

    @Test
    fun whatHasANumberHasItsNameWithLargeTypeAsWell() {
        for (floor in StoreRoom.place.floors) {
            val asked =
                StoreRoom.place.things.spots
                    .filter { it.at.floor == floor.id }
                    .map { it.label }
            for (tall in listOf(860f, 940f, 1520f)) {
                val written = signsOf(floor, Size(720f, tall), 1.5f).labels.map { it.text }
                assertEquals("${floor.id} at $tall", emptyList<String>(), asked - written.toSet())
            }
        }
    }

    private fun signsOf(
        floor: FloorPlan,
        picture: Size,
        large: Float,
    ) = PlanSigns(
        floor,
        StoreRoom.place.pins(floor.id),
        PlanSizes(26f, 8f, 48f, 48f) { sizes.measure(it) * large },
        picture,
    )

    private fun uncut(
        floor: FloorPlan,
        picture: Size,
        large: Float,
    ) {
        val signs = signsOf(floor, picture, large)
        val edges = floor.marks.mapNotNull { signs.outline(it.id) }.map { it.frame() }
        val room =
            floor.walls
                .flatMap { listOf(it.from, it.to) }
                .map(signs.layout::toPicture)
                .frame()
        for (name in signs.labels) {
            val cut = (edges + room).filter { it.overlaps(name.box) && it.intersect(name.box) != name.box }
            assertEquals("${name.text} of ${floor.id} in $picture at $large", emptyList<Rect>(), cut)
        }
    }

    private fun List<Offset>.frame() = Rect(minOf { it.x }, minOf { it.y }, maxOf { it.x }, maxOf { it.y })

    @Test
    fun aRoomHasItsNameInItself() {
        val left =
            PlanArea("left", "Left", listOf(PlanPoint(0, 0), PlanPoint(300, 0), PlanPoint(300, 400), PlanPoint(0, 400)))
        val crowd = List(12) { PlanMark("$it", MarkKind.LIGHT, "Lamp $it", listOf(PlanPoint(20 + it * 25, 200))) }
        val signs =
            PlanSigns(
                FloorPlan("plan", PlanFrame(600, 400), emptyList(), listOf(left), crowd),
                emptyList(),
                sizes,
                pictures.first(),
            )
        val name = signs.labels.single { it.text == "Left" }.box
        assertTrue(name.left >= signs.layout.floor.left && name.right <= signs.layout.floor.center.x)
    }

    @Test
    fun aNumberMovesAsideButAStandAndACrossStayWhereTheyAre() {
        val here = PlanPoint(200, 200)
        val pins =
            listOf(
                PlanPin("one", "One", here, PlanSign.Thing(1)),
                PlanPin("a", "A", here, PlanSign.Stand("A", 0)),
                PlanPin("two", "Two", here, PlanSign.Thing(2)),
            )
        val signs = PlanSigns(FloorPlan("plan", PlanFrame(400, 400), emptyList()), pins, sizes, pictures.first())
        val centres = signs.pins.associate { it.pin.id to it.centre }
        assertEquals(signs.layout.toPicture(here), centres["a"])
        assertEquals(3, centres.values.distinct().size)
        assertTrue(centres.values.all { one -> centres.values.all { it == one || (it - one).getDistance() >= 40f } })
    }

    @Test
    fun aTouchGivesTheSignThenTheThingThenTheNearestWithinReach() {
        val square = listOf(PlanPoint(100, 100), PlanPoint(200, 100), PlanPoint(200, 200), PlanPoint(100, 200))
        val inner = listOf(PlanPoint(140, 140), PlanPoint(160, 140), PlanPoint(160, 160), PlanPoint(140, 160))
        val wall =
            PlanWall(
                "wall",
                PlanPoint(0, 0),
                PlanPoint(400, 0),
                listOf(PlanOpening("door", OpeningKind.DOOR, "Door", 300, 80)),
            )
        val marks =
            listOf(PlanMark("box", MarkKind.THING, "Box", square), PlanMark("cup", MarkKind.THING, "Cup", inner))
        val pins = listOf(PlanPin("corner", "Corner", PlanPoint(200, 200), PlanSign.Tape))
        val signs =
            PlanSigns(
                FloorPlan("plan", PlanFrame(400, 400), listOf(wall), marks = marks),
                pins,
                sizes,
                pictures.first(),
            )

        fun touch(
            x: Int,
            y: Int,
        ) = signs.namesAt(signs.layout.toPicture(PlanPoint(x, y)))
        assertEquals("corner", touch(195, 195).first())
        assertEquals("cup", touch(150, 150).first())
        assertEquals(listOf("box", "cup"), touch(125, 125))
        assertEquals("corner", touch(210, 210).first())
        assertEquals("door", touch(340, 10).first())
        assertEquals(emptyList<String>(), touch(320, 320))
    }

    @Test
    fun numbersAndLettersCountThroughTheWholePlace() {
        fun signs(floor: String) = StoreRoom.place.pins(floor).associate { it.id to it.sign }
        assertEquals(PlanSign.Thing(1), signs("ground")["square"])
        assertEquals(PlanSign.Stand("A", 318), signs("ground")["a"])
        assertEquals(setOf("d", "hatch", "trunk", "hatch-a", "hatch-b", "hatch-c"), signs("loft").keys)
        assertEquals(PlanSign.Thing(6), signs("loft")["hatch"])
        assertEquals(PlanSign.Stand("D", 27), signs("loft")["d"])
    }

    @Test
    fun aViewEndsAtTheFirstWall() {
        for (wall in 0..50) assertEquals(wall, farthest(50) { it <= wall })
    }

    private val sizes =
        PlanSizes(disc = 22f, gap = 8f, band = 60f, reach = 48f) { text -> Size(text.length * 12f, 32f) }

    private fun crosses(
        name: Rect,
        signs: PlanSigns,
    ): Boolean =
        List(30) { signs.outline("mark$it") }.filterNotNull().any { corners ->
            val thing =
                Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
            name.overlaps(thing) && name.intersect(thing) != name
        }

    private fun crowd(
        random: Random,
        count: Int,
        picture: Size,
    ): PlanSigns {
        fun point() = PlanPoint(random.nextInt(0, 600), random.nextInt(0, 400))
        val marks =
            List(count) { index ->
                val corner = PlanPoint(random.nextInt(0, 500), random.nextInt(0, 300))
                val far = PlanPoint(corner.x + random.nextInt(5, 100), corner.y + random.nextInt(5, 100))
                val outline = listOf(corner, PlanPoint(far.x, corner.y), far, PlanPoint(corner.x, far.y))
                PlanMark("mark$index", MarkKind.THING, "Thing $index".padEnd(random.nextInt(4, 24), 'x'), outline)
            }
        val pins =
            List(count) {
                val sign = if (it % 3 == 0) PlanSign.Stand("A", 0) else PlanSign.Thing(it)
                PlanPin("pin$it", "Pin $it", point(), sign)
            }
        val whole = listOf(PlanPoint(0, 0), PlanPoint(600, 0), PlanPoint(600, 400), PlanPoint(0, 400))
        val plan = FloorPlan("plan", PlanFrame(600, 400), emptyList(), listOf(PlanArea("room", "Room", whole)), marks)
        return PlanSigns(plan, pins, sizes, picture)
    }
}
