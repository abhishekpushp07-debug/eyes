package studio.surfaces.place

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import studio.engine.place.Places
import studio.engine.place.evidence
import studio.render.scene3d.api.ScenePoint
import studio.script.model.Words
import studio.surfaces.StoreRoomPlace
import studio.ui.phone.plan.PlanLayout
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The crate is 100 cm wide, the hatch above it 60. */
@Suppress("MagicNumber") // Centimetres of the store room.
internal class CarriedLengthTest {
    private val place = StoreRoomPlace.place
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
    private val hatch = checkNotNull(Places.evidence(place, "hatch-a", "hatch-b"))

    private fun Tape.room() = ends.map { place.point(it.at) }

    private fun ScenePoint.length() = sqrt(this dot this)

    /** Where the old length ends, seen from the second point: metres along the way on, and metres beside it. */
    private fun Tape.past(): Pair<Double, Double> {
        val (first, second) = room()
        val way = second - first
        val beyond = checkNotNull(laid).end(first, second) - second
        val along = (beyond dot way) / way.length()
        return along to (beyond - way * (along / way.length())).length()
    }

    @Test
    fun theCrateStandsOutOverTheHatchFromWhicheverEnd() {
        for (names in listOf(listOf("hatch-a", "hatch-b"), listOf("hatch-b", "hatch-a"))) {
            val tape = place.tape(names, crate)
            assertEquals(Laid(old = 100, new = 60), tape.laid)
            assertEquals(names, tape.ends.map { it.id })
            val (along, beside) = tape.past()
            assertEquals(0.4, along, 1e-9)
            assertEquals(0.0, beside, 1e-9)
        }
    }

    @Test
    fun aShorterOneLeavesAGap() {
        val tape = place.tape(listOf("crate-b", "crate-a"), hatch)
        assertEquals(-40, tape.laid?.over)
        assertEquals(-0.4, tape.past().first, 1e-9)
    }

    @Test
    fun onTheDrawingItIsAsLongAsInTheRoom() {
        val layout = PlanLayout(place.floors.last().frame, Size(1080f, 1440f))
        for (old in listOf(crate, checkNotNull(Places.evidence(place, "hatch-b", "hatch-c")))) {
            val tape = place.tape(listOf("hatch-a", "hatch-b"), old)
            val (first, second) = tape.ends.map { layout.toPicture(it.at.at) }
            val laid = checkNotNull(tape.laid)
            val end: Offset = laid.end(first, second)
            assertEquals(laid.old * layout.scale, (end - first).getDistance(), 0.1f)
            assertEquals(laid.over * layout.scale, (end - second).getDistance(), 0.1f)
        }
    }

    @Test
    fun theNumberAndTheSentenceSayBothLengthsAndWhatIsLeft() {
        val words = Words.of("en")
        val long = place.tape(listOf("hatch-a", "hatch-b"), crate)
        assertEquals("60 cm  +40", long.number(words))
        assertEquals("60 cm. The old one is 100 cm, 40 cm too long. hatch-a to hatch-b", long.said(words))
        val short = place.tape(listOf("crate-a", "crate-b"), hatch)
        assertEquals("100 cm  \u221240", short.number(words))
        assertTrue(short.said(words).startsWith("100 cm. The old one is 60 cm, 40 cm short"))
        val even = place.tape(listOf("window-a", "window-b"), crate)
        assertEquals("100 cm", even.number(words))
        assertTrue(even.said(words).startsWith("100 cm. The old one is 100 cm too"))
    }

    /** On a small phone with large letters the whole sentence has four lines. The name of the thing is read once. */
    @Test
    fun twoCornersOfOneThingNameItOnceAndTwoThingsAreBothNamed() {
        val words = Words.of("en")
        for ((names, told) in listOf(
            listOf("hatch-a", "hatch-b") to "Hatch, first corner to second corner",
            listOf("hatch-c", "hatch-a") to "Hatch, third corner to first corner",
            listOf("crate-a", "square-a") to "Crate, first corner to Clean square, first corner",
        )) {
            val said = StoreRoomPlace.named.tape(names, if (names.first() == "crate-a") hatch else crate).said(words)
            assertEquals(told, said.substringAfterLast(". "))
        }
    }

    @Test
    fun nothingIsLaidOnItselfOnOneEndOrFromAnotherPlace() {
        val elsewhere = checkNotNull(Places.evidence(place.copyAs("yard"), "crate-a", "crate-b"))
        assertNull(place.tape(listOf("crate-b", "crate-a"), crate).laid)
        assertNull(place.tape(listOf("hatch-a"), crate).laid)
        assertNull(place.tape(listOf("hatch-a", "hatch-b"), elsewhere).laid)
    }
}
