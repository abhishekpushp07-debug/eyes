package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PaperBox
import studio.surfaces.spokenScreen
import studio.ui.kit.StudioTheme
import studio.ui.phone.paper.Cut
import studio.ui.phone.paper.CutPair
import studio.ui.phone.paper.Laid
import studio.ui.phone.paper.PairLooks
import studio.ui.phone.paper.PairStrip
import studio.ui.phone.paper.PairStripView
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The disguised note leans the other way. Leaned back, its letters lie on those of the first note; letters of the other hand do not. */
@Suppress("MagicNumber") // Degrees and shares of the ink.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InkFitTest {
    @Test
    fun theDisguiseComesOffWithOneLean() {
        val leans = PLACES.map { lay("note-c", it).lean }
        assertTrue(
            leans.count { abs(it - 30f) <= 5f } == leans.size,
            "Every one asks for the same lean: $leans",
        )
    }

    @Test
    fun aCutLiesOnItselfWithoutALean() {
        for (index in PLACES) {
            val laid = lay("note-a", index)
            assertEquals(listOf(0f, 0f, 1f, 0f), laid.run { listOf(right, down, height, lean) })
        }
    }

    /**
     * A hand that leans its letters the other way still draws its cross-strokes level and in their place. Laid over one another,
     * two letters of one hand fall together with stem and stroke. Of two hands a part of the ink stands out, wherever they lie.
     */
    @Test
    fun theCrossStrokesOfOneHandLieOnOneAnother() {
        val seen = ALONE.mapValues { (other, places) -> places.map { standsOut(other, it) } }
        assertTrue(seen.getValue("note-c").all { it < 0.1f }, "One hand: $seen")
        assertTrue(seen.getValue("note-b").all { it > 0.2f }, "Two hands: $seen")
    }

    /** The part of the ink of both letters that lies away from all ink of the other one, as the strip draws them. */
    private fun standsOut(
        other: String,
        index: Int,
    ): Float =
        HandNotes("note-a", other, "same", "tail", "cross-stroke", "dot").use { notes ->
            val desk = notes.desk()
            val table = HandTable(desk.question)
            val sheets = desk.question.run { listOf(held, others.first()) }.map { DrawnPaper(it, null) }
            val boxes =
                listOf(MINE, index).mapIndexed { at, place ->
                    table.spots(at == 1).filter { it.trait == "cross-stroke" }[place].box
                }
            val laid =
                runBlocking { lie(HandNotes.picture("note-a"), HandNotes.picture(other), boxes[0] to boxes[1]) {} }
            val (first, second) =
                listOf(0, 1).map { shown ->
                    var ink = emptySet<Pair<Int, Int>>()
                    spokenScreen({
                        StudioTheme(dark = false, reduceMotion = true) {
                            Box(Modifier.padding(80.dp)) {
                                val cut = { at: Int, height: Float ->
                                    @Composable {
                                        val size = Modifier.height((150 * height).dp).alpha(if (at == shown) 1f else 0f)
                                        desk.inkCut(sheets[at], boxes[at], size)
                                    }
                                }
                                CutPair(true, laid = laid, first = cut(0, 1f), second = cut(1, laid.height))
                            }
                        }
                    }) {
                        ink =
                            drawn().run {
                                (0 until width * height)
                                    .map { it % width to it / width }
                                    .filter { (x, y) -> inked(getPixel(x, y)) }
                                    .toSet()
                            }
                    }
                    ink
                }
            (first.away(second) + second.away(first)).toFloat() / (first.size + second.size)
        }

    /** How many of these points have none of the [others] within a few pixels. A pen is never set down twice on one line. */
    private fun Set<Pair<Int, Int>>.away(others: Set<Pair<Int, Int>>): Int =
        count { (x, y) -> (-NEAR..NEAR).none { down -> (-NEAR..NEAR).any { (x + it) to (y + down) in others } } }

    /** Where nothing is drawn there is no colour, and that is not black. */
    private fun inked(colour: Int) = Color.alpha(colour) == 255 && Color.green(colour) < 160

    /** Also when the second picture has another shape: both sheets are as wide as their window. */
    @Test
    fun twoCutsOfDifferentHeightLieAtTheTrueRatio() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val table = HandTable(notes.desk().question)
            val (mine, other) = listOf(false, true).map { second -> table.spots(second).map { it.box } }
            val (first, second) = HandNotes.picture("note-a") to HandNotes.picture("note-c")
            val one = mine.first()
            val upper = other.filter { it.y + it.height < 0.5 }
            for (two in listOf(upper.maxBy { it.height }, upper.minBy { it.height })) {
                val inked = two.height * second.height / (one.height * first.height)
                assertTrue(abs(inked - 1) > 0.05, "They differ: $inked")
                assertEquals(inked.toFloat(), runBlocking { lie(first, second, one to two) {} }.height, 0.001f)
                val low = second.asAndroidBitmap().let { Bitmap.createBitmap(it, 0, 0, it.width, it.height / 2) }
                val high = PaperBox(two.x, two.y * 2, two.width, two.height * 2)
                val laid = runBlocking { lie(first, low.asImageBitmap(), one to high) {} }
                assertEquals(inked.toFloat(), laid.height, 0.001f)
            }
        }

    /** The eye compares two letters on the strip before a finger lays them over one another. */
    @Test
    fun theStripDrawsBothCutsAtTheirTrueRatio() {
        val strip = PairStrip<String>().tap("tail", false).tap("tail", true)
        for (height in listOf(0.7f, 1f, 1.5f)) {
            val seen = mutableMapOf<Boolean, Int>()
            spokenScreen({
                PairStripView(strip, PairLooks("", { it }, { "" }) { Laid(height = height) }, {}) { cut, size ->
                    Box(size.width(20.dp).onSizeChanged { seen[cut.second] = it.height })
                }
            }) {
                nodes()
                val (first, second) = listOf(false, true).map(seen::getValue)
                assertEquals(56, maxOf(first, second), "The taller one fills the strip")
                assertTrue(abs(second - first * height) <= 1, "$height: $first, $second")
            }
        }
    }

    /** The search takes many frames. Nobody may see a cut change its size at the end of it. */
    @Test
    fun theHeightIsKnownBeforeTheSearchIsOver() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val table = HandTable(notes.desk().question)
            for (second in listOf(false, true)) table.lift(table.spots(second).first { it.trait == "lean" }, second)
            val lying = Lying(table, 1f)
            val before = lying.of("lean")
            assertEquals(0f, before.lean)
            runBlocking(BroadcastFrameClock()) {
                val clock = coroutineContext[MonotonicFrameClock] as BroadcastFrameClock
                val search = launch { lying.find(HandNotes.picture("note-a"), HandNotes.picture("note-c")) }
                while (search.isActive) {
                    clock.sendFrame(0)
                    yield()
                }
            }
            val after = lying.of("lean")
            assertTrue(after.lean != 0f, "It was laid")
            assertEquals(before.height, after.height)
            assertTrue(abs(before.height - 1) > 0.01, "${before.height}")
        }

    private fun lay(
        other: String,
        index: Int,
    ) = runBlocking {
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val table = HandTable(notes.desk().question)
            val spots = { second: Boolean -> table.spots(second).filter { it.trait == "tail" } }
            table.lift(spots(false)[index], false)
            table.lift(spots(true)[index], true)
            val (first, second) = listOf(false, true).map { table.box(Cut("tail", it)) }
            lie(
                HandNotes.picture("note-a"),
                HandNotes.picture(other),
                first to
                    if (other ==
                        "note-a"
                    ) {
                        first
                    } else {
                        second
                    },
            ) {}
        }
    }

    private companion object {
        val PLACES = 0..7

        /** Letters t whose cut holds no part of the next letter: that ink would be measured too. */
        const val MINE = 1
        const val NEAR = 5
        val ALONE = mapOf("note-c" to listOf(2, 3), "note-b" to listOf(0, 1))
    }
}
