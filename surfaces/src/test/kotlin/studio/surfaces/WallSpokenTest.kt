package studio.surfaces

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.DarkSpan
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallState
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A wall as a list, camera by camera. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes of an invented wall.
internal class WallSpokenTest {
    private val words =
        FilmWords(
            listOf(MomentMark(25, 74, "A man comes in"), MomentMark(50, 199, "He goes out by the door")),
            listOf(HeardLine(100, 149, "Who is there?", "Guard")),
        )
    private val hole = DarkSpan(15 * MINUTE, 18 * MINUTE)
    private val sample = WallSample.clock(4, listOf(hole.copy(text = "No signal")), mapOf("gate" to 4 * MINUTE), hole)
    private val films =
        FilmTable(WallSample.films.films.map { if (it.id.value == "yard-film") it.copy(words = words) else it })
    private val state = WallState(WallClock(sample.wall, films))

    private fun listed(play: WallHands.() -> Unit) =
        hands {
            show(state, give = {}, keep = {})
            tap("See it as a list")
            play()
        }

    /** The lines of the list from top to bottom. */
    private fun WallHands.lines() = nodes().filter { it.clickable && " – " in it.said }.map { it.said }

    /** The first line with these words, else the last button: what stands in the picture comes before the list. */
    private fun WallHands.read(words: String) {
        val all = nodes().filter { it.clickable && words in it.said }
        (all.firstOrNull { " – " in it.said } ?: all.last()).activate()
        pass(FRAME)
    }

    @Test
    fun aCameraTellsItsWholeTimeInOrder() =
        listed {
            assertTrue(nodes().any { it.said.startsWith("Yard, 22:00:00 to 22:20:00, Tap a line") })
            val lines = lines()
            assertEquals(
                listOf(
                    "22:00:00 – 22:01:39, Nothing moves until 22:01:40",
                    "22:01:41 – 22:01:42, A man comes in",
                    "22:01:42 – 22:01:47, He goes out by the door",
                    "22:01:44 – 22:01:45, Guard: Who is there?",
                    "22:01:48 – 22:06:40, Nothing moves until 22:06:41",
                ),
                lines.take(5),
            )
            assertTrue("22:15:00 – 22:17:59, No picture until 22:18:00" in lines, "$lines")
            read("Look in Corridor")
            assertTrue(nodes().any { it.said.startsWith("Corridor, 22:00:00") })
            assertTrue("22:15:00 – 22:17:59, No signal" in lines())
            assertTrue("22:06:58 – 22:07:05, A film of 8 seconds" in lines(), "without words it is still there")
        }

    /** The wall begins when four tenths of a second of it are left. */
    @Test
    fun aFilmThatIsAlmostOverIsStillThere() =
        hands {
            val longer = FilmTable(WallSample.films.films.map { it.copy(size = it.size.copy(frames = 210)) })
            val wall = WallSample.clock(4, fast = mapOf("yard" to -108 * SECOND)).wall
            show(WallState(WallClock(wall, longer)), give = {}, keep = {})
            tap("See it as a list")
            assertEquals("22:00:00, A film of 1 seconds", nodes().first { "A film of" in it.said }.said)
        }

    @Test
    fun aTouchMovesTheLineAndStopsTheClock() =
        listed {
            state.toggle()
            pass(FRAME * 4)
            assertTrue(state.playing)
            read("He goes out")
            assertEquals(102 * SECOND to false, state.place to state.playing)
            read("He goes out")
            assertEquals(107_960L, state.place)
            assertEquals(listOf("He goes out"), selected().map { it.substringAfter(", ").take(11) })
        }

    private fun WallHands.selected() =
        nodes().filter { " – " in it.said && it.config.getOrNull(SemanticsProperties.Selected) == true }.map { it.said }

    @Test
    fun aClockIsSetByMinutesAndSecondsAndThenTheHoleIsThere() =
        listed {
            val gate = state.wall.feeds.last()
            read("Look in Gate")
            repeat(5) { read("1 min 00 s back") }
            read("1 min 00 s forward")
            repeat(2) { read("0 min 01 s back") }
            read("0 min 01 s forward")
            assertEquals(241 * SECOND, state.clock.shift(gate))
            assertTrue(nodes().any { it.said == "This camera's time, 4 min 01 s back, $HOLE" }, "he hears it at once")
            read("As it is")
            assertEquals(0, state.clock.shift(gate))
            assertTrue(nodes().any { it.said == "This camera's time, As it is" })
            assertFalse(nodes().any { HOLE in it.said })
            repeat(4) { read("1 min 00 s back") }
            assertTrue(lines().last().endsWith("Not recorded at this time"))
            assertNull(state.marked)
            read(HOLE)
            assertEquals(state.lanes.holes.single(), state.marked)
            assertTrue(nodes().any { it.said == "This is my answer" })
            nodes().first { it.clickable && it.said == HOLE }.activate()
            assertNull(state.marked)
        }

    @Test
    fun aWayOutAsksForTheNextCameraAndNoOther() =
        listed {
            read("A man comes in")
            val offered = { nodes().map { it.said }.filter { it.startsWith("Look in") } }
            assertEquals(4, offered().size)
            read("Way out: Door")
            assertEquals(listOf("Look in Stairs", "Look in Gate"), offered())
            read("Way out: Door")
            assertEquals(4, offered().size)
            read("Way out: Door")
            read("Look in Stairs")
            assertEquals(
                listOf("yard", "stairs"),
                state.walk.trail.steps
                    .map { it.feed.id },
            )
            assertEquals("stairs", state.front.id)
        }

    private companion object {
        const val FRAME = WallHands.FRAME
        const val HOLE = "22:15 to 22:18: no camera has a picture"
    }
}
