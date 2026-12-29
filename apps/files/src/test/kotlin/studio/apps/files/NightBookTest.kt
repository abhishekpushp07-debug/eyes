package studio.apps.files

import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.nightBook
import studio.apps.files.log.pages
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.audit.readAloud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A register in somebody's hand: the rows and the answers of the printed form, and nothing that points at an hour. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Lines of the book, counted.
internal class NightBookTest {
    private val words = Words.of("en")
    private val book = AssetId("gate-book")
    private val heads = persistentListOf("Time", "Entry", "By")
    private val taken = mutableListOf<Target>()
    private val frames = ViewFrames()

    private fun line(
        time: String,
        text: String,
        by: String = "P.",
    ) = LogEntry(checkNotNull(StoryClock.parse(time).getOrNull()), text, persistentListOf(by))

    private val night =
        listOf(
            line("22:00", "Quiet"),
            line("23:00", "Two cats"),
            line("00:00", "One cat"),
            line("01:00", "Quiet"),
            line("03:00", "Skarn boat ready, lamp out at the far end of the quay"),
            line("03:00", "Lamp mended"),
            line("06:00", "Quiet. Nobody all night"),
        )
    private val next = listOf(line("22:00", "Rain", "H."), line("23:30", "Rain", "H."), line("05:00", "Dry", "H."))

    private fun show(
        rows: List<LogEntry>,
        answers: LogAnswers = LogAnswers(),
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            CompositionLocalProvider(LocalStudioLexicon provides words) {
                StudioTheme(dark = false) { nightBook(book, rows.toPersistentList(), heads, answers) }
            }
        }
        view.play()
    }

    private val SemanticsNode.spoken get() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    private fun List<SemanticsNode>.named(value: String): SemanticsNode =
        single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { value in it.text }
        }

    private fun SemanticsNode.click() = assertTrue(config[SemanticsActions.OnClick].action?.invoke() == true)

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(3) {
            frames.advance(16)
            measure(
                MeasureSpec.makeMeasureSpec(412, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(915, MeasureSpec.EXACTLY),
            )
            layout(0, 0, 412, 915)
            (getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private fun ComposeView.spaces() = nodes().filter { it.spoken.startsWith("Between") }

    private fun ComposeView.use() {
        nodes().named(words.text(LexKeys.EVIDENCE_USE)).click()
        nodes()
        frames.advance(CONFIRM_MS)
        nodes().named(words.text(LexKeys.DECISION_CONFIRM)).click()
    }

    @Test
    fun everySpaceIsAnAnswerAndTheLongOneIsSpokenOfLikeTheOthers() {
        show(night, LogAnswers(gap = { taken += it })) {
            val expected =
                listOf("22:00 and 23:00", "23:00 and 00:00", "00:00 and 01:00", "01:00 and 03:00", "03:00 and 06:00")
            assertEquals(expected.map { "Between $it" }, spaces().map { it.spoken })
            val heights = spaces().map { it.boundsInRoot.height }
            assertTrue(heights.all { it >= 48f }, "$heights")
            assertEquals(heights[0], heights[2], "The writing makes the height, and these are short")
            val space = spaces().single { it.spoken == "Between 23:00 and 00:00" }
            space.click()
            assertTrue(spaces().single { it.config[SemanticsProperties.Selected] }.spoken == space.spoken)
            assertTrue(taken.isEmpty(), "A bracket is no answer yet")
            use()
            assertEquals(listOf<Target>(Target.Time(StoryClock(23 * 60), StoryClock(0))), taken)
        }
    }

    private fun heard(answers: LogAnswers): Set<String> {
        var heard = emptySet<String>()
        show(night, answers) {
            nodes()
            heard = readAloud().toSet()
        }
        return heard
    }

    @Test
    fun aQuestionSilencesNoLine() {
        val asked = heard(LogAnswers(gap = { taken += it }))
        assertEquals(heard(LogAnswers()), asked.filterNot { it.startsWith("Between") }.toSet())
        assertEquals(5, asked.count { it.startsWith("Between") })
    }

    /** From 01:00 to 03:00 nobody walked. Every entry is short here, so the writing does not explain a difference. */
    @Test
    fun theHourNobodyWalkedLooksLikeEveryOther() {
        val short = listOf("22:00", "23:00", "00:00", "01:00", "03:00", "04:00", "05:00").map { line(it, "Quiet") }
        show(short, LogAnswers(gap = { taken += it })) {
            val spaces = spaces()
            assertEquals("Between 01:00 and 03:00", spaces[3].spoken)
            assertEquals(6, spaces.size)
            assertEquals(1, spaces.map { it.boundsInRoot.size }.distinct().size, "${spaces.map { it.boundsInRoot }}")
            assertEquals(1, spaces.map { node -> node.config.map { it.key.name }.toSet() }.distinct().size)
            val order = spaces.map { it.config[SemanticsProperties.TraversalIndex] }
            assertEquals(1, order.zipWithNext { one, two -> two - one }.distinct().size, "$order")
        }
    }

    /** What lies between the last line of a night and the first of the next can be meant too. */
    @Test
    fun theSpaceOverAPageTurnIsASpaceLikeTheOthers() {
        show(night + next, LogAnswers(gap = { taken += it })) {
            spaces().single { it.spoken == "Between 06:00 and 22:00" }.click()
            use()
            assertEquals(listOf<Target>(Target.Time(StoryClock(6 * 60), StoryClock(22 * 60))), taken)
        }
    }

    @Test
    fun aLineIsAnAnswerAsInThePrintedForm() {
        show(night, LogAnswers(row = { taken += it })) {
            assertEquals(emptyList(), spaces())
            nodes().named("One cat").click()
            use()
            assertEquals(listOf<Target>(LogRowTarget(book, 3)), taken)
        }
        show(night) { assertEquals(emptyList(), spaces()) }
    }

    @Test
    fun aNightGoesFromNoonToNoon() {
        assertEquals(setOf(0, 7), (night + next).pages())
        assertEquals(setOf(0), night.pages())
        assertEquals(emptySet(), emptyList<LogEntry>().pages())
    }

    @Test
    fun oneNightAndTwo() {
        val tall = ShotConfig.PhoneTall
        for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = 1.5f))) {
            shot("night-book-one", config, night)
            shot("night-book-two", config, night + next)
        }
    }

    private fun shot(
        name: String,
        config: ShotConfig,
        rows: List<LogEntry>,
    ) = Shot.capture(name, config) {
        CompositionLocalProvider(LocalStudioLexicon provides words) {
            StudioTheme(dark = config.dark) {
                nightBook(book, rows.toPersistentList(), heads, LogAnswers(gap = {}))
            }
        }
    }

    private companion object {
        const val CONFIRM_MS = 400L
    }
}
