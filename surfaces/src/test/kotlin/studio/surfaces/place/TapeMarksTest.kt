package studio.surfaces.place

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.evidence
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.surfaces.StoreRoomPlace
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plan.PlanLayout
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the tape draws and does, read from its pixels: a picture that is compared as a whole lets a small mark go. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Pixels of a small phone and centimetres of the store room.
internal class TapeMarksTest {
    private val place = StoreRoomPlace.place
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
    private val hatch = checkNotNull(Places.evidence(place, "hatch-a", "hatch-b"))
    private val colors = ColorTokens.Light
    private val ground = Color.Magenta
    private val known =
        mapOf(
            "fits" to colors.pin,
            "over" to colors.danger,
            "line" to colors.link,
            "" to ground,
            "halo" to colors.surface0,
        )

    private fun drawn(what: DrawScope.(MarkPen) -> Unit): Bitmap {
        var seen: Bitmap? = null
        PlaceDesk.open(
            TestHand(place, PlaceSession(place).open(PlaceMeans(model = false, rounds = false))),
            page = {
                StudioTheme(dark = false, reduceMotion = true) {
                    val pen = rememberMarkPen()
                    Canvas(Modifier.fillMaxSize().background(ground)) { what(pen) }
                }
            },
        ) { seen = pass() }
        return checkNotNull(seen)
    }

    /** The mark that is nearest in colour to what lies [far] along the way from [first] to [second], a little beside the line. */
    private fun Bitmap.mark(
        first: Offset,
        second: Offset,
        far: Float,
    ): String {
        val way = second - first
        val at = first + way * far + Offset(-way.y, way.x) / way.getDistance() * 4f
        val pixel = Color(getPixel(at.x.toInt(), at.y.toInt()))
        return known.entries
            .minBy { (_, color) ->
                abs(color.red - pixel.red) + abs(color.green - pixel.green) + abs(color.blue - pixel.blue)
            }.key
    }

    @Test
    fun onThePlanTheOldLengthStandsOutInItsOwnColourOrLeavesTheLineBare() {
        for ((names, old, marks) in listOf(
            Triple(listOf("hatch-a", "hatch-b"), crate, listOf(0.5f to "fits", 1.35f to "over", 1.9f to "")),
            Triple(listOf("crate-a", "crate-b"), hatch, listOf(0.4f to "fits", 0.75f to "")),
        )) {
            val tape = place.tape(names, old)
            val floor = if (names.first() == "hatch-a") place.floors.last() else place.floors.first()
            var ends = emptyList<Offset>()
            val seen =
                drawn { pen ->
                    val layout = PlanLayout(floor.frame, size)
                    ends = tape.ends.map { layout.toPicture(it.at.at) }
                    // The number has its own test and would lie in the way here.
                    tape(tape, layout, "", pen)
                }
            val (first, second) = ends
            assertEquals(marks, marks.map { (far) -> far to seen.mark(first, second, far) }, "$names")
        }
    }

    @Test
    fun inThePictureTheOldLengthStandsOutInItsOwnColourOrLeavesTheLineBare() {
        val sight =
            StoreRoomPlace.scene.stands
                .first()
                .still
                .copy(aspect = 360.0 / 640)
        val middle = sight.eye + sight.look.ahead * 2.0
        val ends = listOf(middle - sight.look.right * 0.3, middle + sight.look.right * 0.1)
        for ((old, marks) in listOf(
            Laid(old = 60, new = 40) to listOf(0.5f to "fits", 1.25f to "over", 1.7f to ""),
            Laid(old = 20, new = 40) to listOf(0.3f to "fits", 0.75f to "", 1.25f to ""),
        )) {
            val seen = drawn { pen -> beam(old, ends, sight, pen) }
            val (first, second) =
                ends.map { end ->
                    checkNotNull(sight.project(end)).run { Offset(x.toFloat() * 360, y.toFloat() * 640) }
                }
            assertEquals(marks, marks.map { (far) -> far to seen.mark(first, second, far) }, "$old")
        }
    }

    /** The columns and the rows that the number covers. */
    private fun number(
        from: Offset,
        to: Offset,
    ): Pair<IntRange, IntRange> {
        val seen = drawn { pen -> reading("100 cm  +40", from, to, pen) }
        val paper = colors.surface0.toArgb()
        val covered =
            (0 until seen.width * seen.height).filter {
                seen.getPixel(it % seen.width, it / seen.width) ==
                    paper
            }
        val (across, down) = covered.map { it % seen.width } to covered.map { it / seen.width }
        return across.min()..across.max() to down.min()..down.max()
    }

    @Test
    fun theNumberIsWholeAtEveryEdgeAndNeverLiesOnItsLine() {
        val whole = number(Offset(100f, 300f), Offset(200f, 300f)).toList().map { it.count() }
        for (way in listOf(Offset(100f, 0f), Offset(0f, 100f), Offset(70f, 70f), Offset(-70f, 70f))) {
            val middle = Offset(180f, 320f)
            val (across, down) = number(middle - way / 2f, middle + way / 2f)
            assertFalse(
                (-50..50).any { (middle + way * (it / 100f)).run { x.toInt() in across && y.toInt() in down } },
                "$way",
            )
        }
        for (edge in listOf(Offset(2f, 300f), Offset(358f, 300f), Offset(180f, 2f), Offset(180f, 638f))) {
            val seen = number(edge, edge + Offset(1f, 1f)).toList().map { it.count() }
            assertTrue(whole.zip(seen).all { (a, b) -> abs(a - b) <= 1 }, "$whole is cut to $seen at $edge")
        }
    }

    @Test
    fun aFingerThatFindsNothingGetsAShakeAndNoneWhenThePhoneIsCalm() {
        for (calm in listOf(false, true)) {
            var misses by mutableIntStateOf(0)
            PlaceDesk.open(
                TestHand(place, PlaceSession(place).open(PlaceMeans(model = false, rounds = false))),
                calm = calm,
                page = {
                    Box(Modifier.fillMaxSize().background(ground), Alignment.Center) { NothingThere(misses) }
                },
            ) {
                misses++
                val left =
                    List(16) { pass(16) }.mapNotNull { seen ->
                        (0 until seen.width).firstOrNull { seen.getPixel(it, seen.height / 2) != ground.toArgb() }
                    }
                val rest = left.last()
                assertTrue(left.size > 8, "the word is there at once")
                assertEquals(!calm, left.any { it < rest - 2 }, "to the left, calm: $calm, $left")
                assertEquals(!calm, left.any { it > rest + 2 }, "to the right, calm: $calm, $left")
            }
        }
    }

    private fun PlaceRef.with(things: RoomThings) = PlaceRef(id, label, floors, stands, things)

    @Test
    fun nothingIsLaidOnTwoCrossesInOnePlace() {
        val points = place.things.tape
        val double = points.first { it.id == "crate-a" }.copy(id = "crate-z")
        val tape = place.with(RoomThings(place.things.spots, points + double)).tape(listOf("crate-a", "crate-z"), hatch)
        assertEquals(0, tape.reading?.centimetres)
        assertNull(tape.laid, "a length cannot be laid along no way at all")
    }

    @Test
    fun aRoomWithoutCrossesOffersNoTape() {
        for (points in listOf(place.things.tape, emptyList())) {
            val room = place.with(RoomThings(place.things.spots, points))
            val open = OpenPlace(room, null, PlaceSession(room).open(PlaceMeans(model = false, rounds = false)))
            spokenScreen({ InWords { PlaceBar(open, PlaceDeeds({ null })) } }) {
                assertEquals(points.isNotEmpty(), nodes().any { it.label == "Measure" })
            }
        }
    }

    @Test
    fun aDeadProcessLeavesTheSlipOpenThatHeWasReading() {
        val means = PlaceMeans(model = false, rounds = false)
        val saver = OpenPlace.saver(place, null, means)
        for (away in listOf(false, true)) {
            val open = OpenPlace(place, null, PlaceSession(place).open(means)).apply { touch(listOf("crate")) }
            if (away) open.reads = false
            val back = assertNotNull(saver.restore(checkNotNull(with(saver) { SaverScope { true }.save(open) })))
            assertEquals("crate" to !away, back.state.thing to back.reads)
        }
    }
}
