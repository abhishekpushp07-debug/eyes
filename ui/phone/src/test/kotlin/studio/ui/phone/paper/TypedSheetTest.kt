package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Invented machines and pages.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TypedSheetTest {
    private val english =
        persistentListOf(
            "The depot closes at six. Every parcel after that waits for the morning desk.",
            "Two boxes went to ████ on Monday. Nobody signed.",
            "The keeper keeps the key. The van came back empty.",
        )
    private val hindi =
        persistentListOf(
            "पिता की चाबी दफ़्तर में है। किताब मेज़ पर रखी है।",
            "मीनू पीछे क्षमा माँगती है। किसी ने पीछे का दरवाज़ा खोला।",
        )

    /** The same words out of four machines, and one page in another script. Each is known from the others at reading size. */
    @Test
    fun fourMachinesAndNoLetterFallsApart() {
        val pages =
            listOf(
                english to TypeHabits(margin = 17, leading = 150, afterStop = 2, sinks = "e", numbers = "1)"),
                english to TypeHabits(leading = 150, sinks = "e", worn = "t", numbers = "1."),
                english to TypeHabits(afterStop = 2, worn = "a", numbers = "(1)"),
                english to TypeHabits(margin = 24, leading = 200),
                hindi to TypeHabits(afterStop = 2, sinks = "क", worn = "प"),
                hindi to TypeHabits(),
            ).map { (lines, habits) -> TypedPaper(lines, HALF, habits) }
        for (screen in listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall.copy(dark = true))) {
            Shot.capture("typed-machines", screen) {
                StudioTheme(dark = screen.dark, reduceMotion = true) {
                    Column(Modifier.fillMaxSize().background(Studio.colors.surface0), Arrangement.spacedBy(4.dp)) {
                        for (pair in pages.chunked(2)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (page in pair) TypedSheet(page, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aSheetIsAsLongAsItsPaperAndLongerWhenMoreIsWrittenOnIt() {
        val seen = heights("typed-long", listOf(3 to TypeHabits(), 70 to TypeHabits()))
        assertEquals(WIDE * HALF.height / HALF.width, seen.first())
        assertTrue(seen.last() > 2 * seen.first(), "$seen")
    }

    /** The gap between two rows is what the player compares, so it is the same inside a paragraph and after it. */
    @Test
    fun everyRowKeepsTheGapOfItsMachine() {
        val (single, double) = heights("typed-gap", listOf(40 to TypeHabits(), 40 to TypeHabits(leading = 200)))
        val top = WIDE * 0.09f
        assertEquals((single - top) * 2, double - top, 40f)
    }

    private fun heights(
        name: String,
        pages: List<Pair<Int, TypeHabits>>,
    ): List<Int> {
        val seen = MutableList(pages.size) { 0 }
        Shot.capture(name, ShotConfig.PhoneSmall) {
            StudioTheme(dark = false, reduceMotion = true) {
                Row(Modifier.verticalScroll(rememberScrollState(LONG)), Arrangement.spacedBy(4.dp)) {
                    pages.forEachIndexed { index, (rows, habits) ->
                        val page =
                            TypedPaper(List(rows) { "Row ${it + 1} of this page." }.toImmutableList(), HALF, habits)
                        TypedSheet(page, Modifier.width(WIDE.dp).onSizeChanged { seen[index] = it.height })
                    }
                }
            }
        }
        return seen
    }

    private companion object {
        val HALF = PaperSize(210, 200)
        const val WIDE = 170
        const val LONG = 10_000
    }
}
