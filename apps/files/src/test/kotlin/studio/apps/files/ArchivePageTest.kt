package studio.apps.files

import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.archive.ArchiveActions
import studio.apps.files.archive.ArchiveCover
import studio.apps.files.archive.ArchiveReading
import studio.apps.files.archive.archiveScreen
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.SeedEntry
import studio.script.model.words.P58Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.ColorTokens
import studio.ui.testkit.ViewFrames
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a reader feels in a long conversation: it opens where it was left, and no find is off the page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Rows, minutes and pixels of invented conversations.
internal class ArchivePageTest {
    private val me = ContactId("me")
    private val words = Words.of(null)

    @Test
    fun aTappedMonthAndASearchAreWhereTheBookOpensAgain() {
        val jumped = reading(talk(2_000) { "Row $it" })
        val month = jumped.book.months[3]
        page(jumped) { press(month.label) }
        assertEquals(month.row, jumped.book.row(jumped.place))
        page(jumped) { assertTrue(month.date.format() in texts(), "The first day of the month is on the page") }

        val searched = reading(talk(2_000) { "Row $it" })
        page(searched) {
            press(SEARCH)
            type("Row 1500")
        }
        page(searched) { assertTrue("Row 1500" in texts(), "The found row is on the page") }
    }

    @Test
    fun typingStaysAtTheFindAndAScrollOfTheReaderMovesIt() {
        val book = reading(talk(600) { "hello number $it" })
        page(book) {
            press(book.book.months[1].label)
            val from = book.book.line(book.book.months[1].row)
            press(SEARCH)
            val lands = "hello".indices.map { land(book, "hello".take(it.inc())) }
            assertEquals(List(5) { from }, lands)
            press("Later")
            press("Later")
            assertEquals(from, land(book, "hel"), "Finds that were passed do not move the start")
            scroll(4_000f)
            val top = book.book.line(book.book.row(book.place))
            assertTrue(top > from + 20)
            assertEquals(top, land(book, "hell"), "A scroll of the reader does")
        }
    }

    @Test
    fun aFindInAMessageTallerThanThePageIsOnThePage() {
        val book = reading(talk(60) { if (it == 30) "needle and thread ".repeat(300) else "Row $it" })
        for (font in listOf(1f, 1.5f)) {
            page(book, font, height = 420) {
                press(SEARCH)
                type("needle")
                assertEquals(300, book.search.finds.value.marks.size)
                for (step in listOf(0, 1, 149, 149)) {
                    book.search.step(step)
                    nodes()
                    val (find, list) = find(book) to list()
                    assertTrue(find.top >= list.top && find.bottom <= list.bottom, "$find in $list")
                    assertTrue(abs(find.center.y - list.center.y) < find.height, "$find in the middle of $list")
                }
            }
        }
    }

    @Test
    fun everyMarkCanBeRead() {
        for (dark in listOf(false, true)) {
            val colors = if (dark) ColorTokens.Dark else ColorTokens.Light
            page(reading(talk(6) { "same words" }), dark = dark) {
                press(SEARCH)
                type("same")
                val marks = nodes().flatMap { it.words() }.flatMap { it.spanStyles }.map { it.item }
                assertEquals(2, marks.toSet().size)
                val weakest =
                    listOf(colors.bubbleIn, colors.bubbleOut, colors.surface3).minOf { bubble ->
                        marks.minOf { it.contrast(colors.onSurfaceHigh, bubble) }
                    }
                System.out.appendLine("Marks dark=$dark, weakest contrast $weakest")
                assertTrue(weakest >= 4.5f, "dark=$dark: $weakest")
            }
        }
    }

    @Test
    fun aShortLastMonthIsMarkedUntilThePageMoves() {
        val book = reading(talk(85, minutes = 240) { "Row $it" })
        val (before, last) =
            book.book.months
                .takeLast(2)
                .map { it.label }
        page(book) {
            press(last)
            assertEquals(last, month())
            assertTrue(
                book.book.month(book.book.row(book.place)) < book.book.months.lastIndex,
                "It cannot rise to the top",
            )
            scroll(-300f)
            assertEquals(before, month())
        }
    }

    @Test
    fun aWordWithoutAFindDoesNotMoveThePage() {
        for (font in listOf(1f, 1.5f)) {
            page(reading(talk(50) { "Row $it" }), font) {
                press(SEARCH)
                val tops =
                    listOf("", "Row", "Row 7", "zebra").map {
                        type(it)
                        list().top
                    }
                assertEquals(1, tops.toSet().size, "$tops at $font")
            }
        }
    }

    /** The number is heard as well as seen. */
    @Test
    fun theBarSaysHowManyThereAreAndWhichOneIsShown() =
        page(reading(talk(30) { if (it % 10 == 5) "the keys" else "Row $it" })) {
            press(SEARCH)
            type("keys")
            assertEquals("3 results", said())
            press("Later")
            assertEquals("2 / 3", said())
            press("Earlier")
            press("Earlier")
            assertEquals("3 / 3", said())
            type("the")
            assertEquals("3 results", said())
            type("lamp")
            assertEquals(words.text(LexKeys.SEARCH_EMPTY), said())
        }

    @Test
    fun backLeavesTheSearchBeforeItLeavesTheBook() =
        page(reading(talk(30) { "Row $it" })) {
            press(SEARCH)
            type("Row 7")
            back()
            assertTrue(nodes().none { SemanticsActions.SetText in it.config }, "The search is closed")
            assertTrue("Dispatch" in texts(), "and the book is still open")
        }

    @Test
    fun aConversationWithNothingToReadSaysSo() {
        val nothing = words.text(P58Words.ARCHIVE_NONE)
        page(reading(emptyList())) {
            assertTrue(nothing in texts())
            assertTrue(nodes().none { SEARCH in it.names() }, "Nothing to search")
        }
        page(reading(talk(1) { "One" })) { assertTrue(nothing !in texts()) }
    }

    private fun talk(
        count: Int,
        minutes: Long = 150,
        text: (Int) -> String,
    ) = List(count) {
        val at = StoryInstant(exampleDate, StoryClock(600)) + it * minutes
        SeedEntry((it - count).toLong(), ThreadId("desk"), at, if (it % 3 == 0) me else ContactId("sender"), text(it))
    }

    private fun page(
        book: ArchiveReading,
        font: Float = 1f,
        dark: Boolean = false,
        height: Int = 640,
        play: Page.() -> Unit,
    ) = ViewFrames().let { frames ->
        frames.mount { view ->
            view.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, font), LocalStudioLexicon provides words) {
                    StudioTheme(dark = dark) {
                        archiveScreen(ArchiveCover("Dispatch", exampleDate), book, me, ArchiveActions({}, {}))
                    }
                }
            }
            Page(frames, view, height).play()
        }
    }

    private class Page(
        private val frames: ViewFrames,
        private val view: ComposeView,
        private val height: Int,
    ) {
        fun nodes(): List<SemanticsNode> {
            repeat(3) {
                frames.advance(200)
                view.measure(
                    MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
                )
                view.layout(0, 0, 360, height)
                (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
            }
            return (view.getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(false)
        }

        fun texts() = nodes().flatMap { it.words() }.map { it.text }

        fun press(label: String) {
            val named = nodes().filter { label in it.names() }
            val button =
                named.firstNotNullOf { node ->
                    generateSequence(node) { it.parent }.firstOrNull {
                        CLICK in
                            it.config
                    }
                }
            assertTrue(checkNotNull(button.config[CLICK].action)())
            nodes()
        }

        fun type(words: String) {
            val field = nodes().single { SemanticsActions.SetText in it.config }
            assertTrue(checkNotNull(field.config[SemanticsActions.SetText].action)(AnnotatedString(words)))
            nodes()
        }

        /** What the bar tells without being asked. */
        fun said(): String =
            nodes()
                .single { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
                .words()
                .single()
                .text

        fun back() {
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            nodes()
        }

        fun land(
            book: ArchiveReading,
            words: String,
        ): Int? {
            type(words)
            return book.search.finds.value.current
                ?.line
        }

        fun scroll(by: Float) {
            assertTrue(checkNotNull(pages().config[SemanticsActions.ScrollBy].action)(0f, by))
            nodes()
        }

        fun list(): Rect = pages().boundsInRoot

        /** The line of the current find, as it is really drawn. */
        fun find(book: ArchiveReading): Rect {
            val mark = checkNotNull(book.search.finds.value.current)
            val words = book.book.lines[mark.line.dec()]
            val node = nodes().first { node -> node.words().any { it.text == words } }
            val laid = mutableListOf<TextLayoutResult>()
            assertTrue(checkNotNull(node.config[SemanticsActions.GetTextLayoutResult].action)(laid))
            return laid.single().getBoundingBox(mark.glyphs.first).translate(node.positionInRoot)
        }

        fun month(): String? =
            nodes()
                .single { it.config.getOrNull(SemanticsProperties.Selected) == true && it.words().isNotEmpty() }
                .words()
                .single()
                .text

        private fun pages() =
            nodes().single {
                SemanticsProperties.VerticalScrollAxisRange in it.config &&
                    it.size.width > 300
            }
    }
}

private const val FLARE = .05f
private const val SEARCH = "Search in this chat"
private val CLICK = SemanticsActions.OnClick

private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text).orEmpty()

private fun SemanticsNode.names() =
    words().map { it.text } + config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

private fun SpanStyle.contrast(
    usual: Color,
    bubble: Color,
): Float {
    val text = (if (color.isSpecified) color else usual).luminance() + FLARE
    val paper = background.compositeOver(bubble).luminance() + FLARE
    return maxOf(text, paper) / minOf(text, paper)
}
