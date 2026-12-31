package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.script.model.Words
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The smallest phone, the largest letters and words twice as long as ours: what leads on keeps its place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class NightRoomTest {
    private val story = LineStory()
    private val given = mutableListOf<Handed>()
    private val words = Lexicon(Words.of("en").snapshot().mapValues { (_, said) -> twice(said) })
    private val book =
        with(LineStory) {
            story.keep(SEEN, BOOK, RANG, TOLD)
            NightBook(story.frame.playback).also { it.lay(story.board(), words) }
        }

    @BeforeTest
    fun large() = RuntimeEnvironment.setFontScale(LARGE)

    @AfterTest
    fun close() = story.close()

    @Test
    fun heCanAlwaysHandInAndAlwaysChange() {
        for (list in listOf(false, true)) {
            given.clear()
            book.asList = list
            val change = if (list) "Line" else "List"
            Glass(still = true, words = words).show({ tool() }) {
                val view = checkNotNull(book.view)
                if (view.marks.silence == null) view.marks.touch(view.plan.rows().first { it is NightRow.Bare })
                pass()
                for (way in listOf(change, "Show this")) assertTrue(seesAll(twice(way)), "$way at ${place(twice(way))}")
                press(twice("Show this"))
                assertTrue(given.isNotEmpty(), "He could not hand it in, as a list: $list")
                press(twice(change))
                assertEquals(!list, book.asList, "He could not change it")
            }
        }
    }

    /** What he works on is there too, with room for his fingers. */
    @Test
    fun theNightKeepsRoomForThreeFingers() =
        Glass(still = true, words = words).show({ tool() }) {
            val view = checkNotNull(book.view)
            val reach = checkNotNull(view.axis).reach
            assertTrue(reach.height > THREE * FINGER, "$reach of ${screen.height}")
            view.resize(NO_PLACE)
            assertEquals(reach, view.axis?.reach, "Without a place on the glass it stays as he left it")
        }

    @Composable
    private fun tool() = nightTool(book, NightQuestion(twice(ASKS)), NightDeeds(give = { given += it }))

    private fun Glass.seesAll(words: String): Boolean {
        assertTrue(says(words), "\"$words\" is not in ${told()}")
        val spot = place(words)
        return !spot.isEmpty &&
            spot.intersect(Rect(Offset.Zero, Size(screen.width.toFloat(), screen.height.toFloat()))) == spot
    }

    private companion object {
        const val LARGE = 2f
        const val THREE = 3
        const val NO_PLACE = 0.0
        const val ASKS = "For how long can nobody speak for Tarun?"

        fun twice(words: String) = "$words $words"
    }
}
