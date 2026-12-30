package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedRecord
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.wall.HoleBands
import studio.surfaces.wall.WallState
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The band of a hole, by its pixels and under a finger. A lane's line runs from 102 to 348 on a phone of 360. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes of an invented wall and pixels of its lanes.
internal class HoleBandTest {
    private val state = WallState(WallSample.wrong())
    private val gate = state.wall.feeds.last()

    /** Three lanes are dark there and the fourth a little later: no band, until its clock is right. */
    @Test
    fun aBandStandsExactlyWhereNoCameraHasAPicture() =
        hands {
            show(state)
            assertEquals(emptyList(), band())
            state.set(gate, 4 * MINUTE)
            assertBand(15, 18)
            state.set(gate, 3 * MINUTE)
            assertBand(16, 18)
            state.set(gate, 0)
            assertEquals(emptyList(), band())
        }

    @Test
    fun aMarkedBandLooksChosenAndTheReaderHearsIt() =
        hands {
            state.set(gate, 4 * MINUTE)
            show(state)
            val plain = edge()
            assertFalse(hole()[SemanticsProperties.Selected])
            assertTrue(checkNotNull(hole()[SemanticsActions.OnClick].action)())
            assertEquals(state.lanes.holes.single(), state.marked)
            assertTrue(edge() != plain)
            assertTrue(hole()[SemanticsProperties.Selected])
            state.mark(state.lanes.holes.single())
            assertEquals(plain, edge())
        }

    /** The times of all lanes stand on it. */
    @Test
    fun whatStandsOnABandCanBeRead() {
        state.set(gate, 4 * MINUTE)
        for (dark in listOf(true, false)) {
            var ink = Color.Unspecified
            var page = Color.Unspecified
            val frames = ViewFrames()
            frames.mount { view ->
                view.setContent {
                    StudioTheme(dark = dark) {
                        ink = Studio.colors.onSurfaceMedium
                        page = Studio.colors.surface0
                        Box(Modifier.fillMaxSize().background(page)) { HoleBands(state, Modifier.fillMaxSize()) }
                    }
                }
                frames.advance(WallHands.FRAME)
                val paper = Bitmap.createBitmap(WallHands.WIDE, WallHands.HIGH, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(paper))
                val inside = (272..322).map { Color(paper.getPixel(it, 300)) }
                val ground =
                    inside
                        .groupingBy { it }
                        .eachCount()
                        .maxBy { it.value }
                        .key
                assertTrue(ground != page, "there is a band")
                val (light, deep) = listOf(ink.luminance(), ground.luminance()).sortedDescending()
                assertTrue((light + 0.05f) / (deep + 0.05f) >= 4.5f, "dark $dark: $ink on $ground")
            }
        }
    }

    @Test
    fun theButtonsOfALaneStandBeforeTheBand() {
        fun buttons(holes: Boolean): List<Int> {
            var row = emptyList<Int>()
            hands {
                val wall = WallState(WallSample.wrong())
                wall.set(wall.wall.feeds.last(), 4 * MINUTE)
                if (!holes) wall.set(wall.wall.feeds[2], 10 * MINUTE)
                wall.slide.lift(wall.wall.feeds.last())
                show(wall)
                pass(WallHands.SETTLED)
                assertEquals(holes, band(lane("Stairs").boundsInRoot.bottom).isNotEmpty())
                val y =
                    find(BACK)
                        .boundsInRoot.center.y
                        .toInt()
                row = paint().run { (110..346).map { getPixel(it, y) } }
            }
            return row
        }
        assertEquals(buttons(holes = false), buttons(holes = true))
    }

    @Test
    fun aNarrowHoleIsAsWideAsAFinger() =
        hands {
            val wall = dark(DarkSpan(10 * MINUTE, 11 * MINUTE))
            show(wall)
            val middle = lane("Stairs").boundsInRoot.topLeft + Offset(102 + 246 * 10.5f / 20 - 6, 30f)
            for (beside in listOf(-20f, 20f)) {
                tap(middle + Offset(beside, 0f))
                assertEquals(wall.lanes.holes.single(), wall.marked)
                wall.mark(wall.lanes.holes.single())
            }
            tap(middle + Offset(40f, 0f))
            assertNull(wall.marked)
            assertEquals("stairs", wall.front.id)
        }

    @Test
    fun everyHoleIsMarkedAndKeptByItself() =
        hands {
            val kept = mutableListOf<Target>()
            val wall = dark(DarkSpan(2 * MINUTE, 5 * MINUTE), DarkSpan(12 * MINUTE, 16 * MINUTE))
            show(wall, keep = kept::add)
            tap("22:12 to 22:16: no camera has a picture")
            tap("Keep these 4 minutes")
            find("Kept")
            tap("22:02 to 22:05: no camera has a picture")
            tap("Keep these 3 minutes")
            val start = wall.wall.span.starts
            val holes = listOf(12L to 16L, 2L to 5L).map { (from, to) -> SpanTarget(start + from, start + to, "north") }
            assertEquals<List<Target>>(holes, kept)
            assertTrue(nodes().none { it.said == "This is my answer" }, "nobody has asked")
        }

    @Test
    fun theMarkIsTheHoleAsItIsNowAndGoesWithIt() =
        hands {
            val kept = mutableListOf<Target>()
            state.set(gate, 4 * MINUTE)
            show(state, keep = kept::add)
            tap(HOLE)
            state.set(gate, 3 * MINUTE)
            tap("Keep these 2 minutes")
            val start = state.wall.span.starts
            assertEquals<List<Target>>(listOf(SpanTarget(start + 16, start + 18, "north")), kept)
            state.set(gate, 0)
            assertTrue(nodes().none { "Keep" in it.said || "no camera" in it.said })
        }

    private fun dark(vararg holes: DarkSpan): WallState {
        val wall = WallSample.clock(4).wall
        val feeds = wall.feeds.map { it.copy(record = FeedRecord(emptyList(), holes.toList())) }
        return WallState(WallClock(wall.copy(feeds = feeds), WallSample.films))
    }

    /** Where the page is another than beside it, between two lanes, where nothing else is drawn. */
    private fun WallHands.band(y: Float = lane("Yard").boundsInRoot.bottom): List<Int> {
        val paper = paint()
        val page = paper.getPixel(200, y.toInt() - 1)
        return (106..346).filter { paper.getPixel(it, y.toInt() - 1) != page }
    }

    private fun WallHands.assertBand(
        from: Int,
        to: Int,
    ) {
        val found = band()
        val wanted = listOf(from, to).map { 102 + 246f * it / 20 }
        assertTrue(found.isNotEmpty() && abs(found.first() - wanted.first()) <= 1.5f, "$found is not $wanted")
        assertTrue(abs(found.last() - wanted.last()) <= 1.5f, "$found is not $wanted")
        assertEquals(found.last() - found.first() + 1, found.size, "one band")
    }

    /** The band itself, not the bar that says its minutes once it is marked. */
    private fun WallHands.hole(): SemanticsConfiguration =
        nodes().single { it.said == HOLE && SemanticsProperties.Selected in it.config }.config

    private fun WallHands.edge(): Int = paint().getPixel(286, lane("Yard").boundsInRoot.bottom.toInt() - 1)

    private companion object {
        const val HOLE = "22:15 to 22:18: no camera has a picture"
        const val BACK = "0 min 01 s back"
    }
}
