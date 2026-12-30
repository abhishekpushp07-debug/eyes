package studio.surfaces.paper

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.MonotonicFrameClock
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
import studio.ui.phone.paper.Cut
import studio.ui.phone.paper.Laid
import studio.ui.phone.paper.PairLooks
import studio.ui.phone.paper.PairStrip
import studio.ui.phone.paper.PairStripView
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The disguised note leans the other way. Turned, its letters lie on those of the first note; letters of the other hand do not. */
@Suppress("MagicNumber") // Degrees and shares of the ink.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InkFitTest {
    @Test
    fun theDisguiseComesOffWithOneTurn() {
        val turns = PLACES.map { lay("note-c", it).turn }
        assertTrue(
            turns.count { abs(it - 30f) <= 5f } == turns.size,
            "Every one asks for the same turn: $turns",
        )
    }

    @Test
    fun aCutLiesOnItselfWithoutATurn() {
        for (index in PLACES) {
            val laid = lay("note-a", index)
            assertEquals(listOf(0f, 0f, 1f, 0f), laid.run { listOf(right, down, height, turn) })
        }
    }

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
            assertEquals(0f, before.turn)
            runBlocking(BroadcastFrameClock()) {
                val clock = coroutineContext[MonotonicFrameClock] as BroadcastFrameClock
                val search = launch { lying.find(HandNotes.picture("note-a"), HandNotes.picture("note-c")) }
                while (search.isActive) {
                    clock.sendFrame(0)
                    yield()
                }
            }
            val after = lying.of("lean")
            assertTrue(after.turn != 0f, "It was laid")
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
    }
}
