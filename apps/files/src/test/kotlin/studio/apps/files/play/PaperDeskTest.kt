@file:Suppress("MagicNumber") // Pixels of the smallest phone, and an invented day.

package studio.apps.files.play

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.filesApp
import studio.apps.files.filesHost
import studio.apps.files.playing
import studio.engine.session.Intent
import studio.script.model.Words
import studio.script.model.ir.OpContext
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What came out of play lies in his files beside the papers of the title, and he finds, opens and leaves it like one of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperDeskTest {
    private val frames = ViewFrames()
    private val tonight =
        PaperRow("e2", "The second day", "Record · 2 Jan 2030", persistentListOf("Who shut the gate?"))
    private val before = PaperRow("e1", "The first day", "Record · 1 Jan 2030", persistentListOf("Nobody came."))
    private var title = PaperSample.title
    private val written = GivenPapers(PaperShelf(persistentListOf(tonight, before)))

    @Test
    fun hisPapersStandUnderAHeadingBelowTheFilesTheNewestFirst() =
        files {
            assertEquals(listOf("Files", "", "Work", "Notes", WRITTEN, tonight.title, before.title), names())
            assertTrue(SemanticsProperties.Heading in named(WRITTEN).config)
            for (paper in listOf(tonight, before)) {
                val row = named(paper.title)
                assertEquals(listOf(paper.title, paper.note), row.texts(), "one row, and it says what it is")
                assertEquals(Role.Button, row.config[SemanticsProperties.Role])
                assertTrue(row.boundsInRoot.height >= 48f)
            }
        }

    @Test
    fun withoutHisPapersTheListIsTheOneItWas() {
        var bare = emptyList<Any>()
        files(papers = null) { bare = nodes().map { it.texts() to it.boundsInRoot } }
        written.shelf = PaperShelf(persistentListOf())
        files { assertEquals(bare, nodes().map { it.texts() to it.boundsInRoot }) }
    }

    /** A title may have a hearing and no `files.toml`, and before the first word is said there is nothing at all. */
    @Test
    fun aPhoneWithoutAnyFileStillHoldsHisPapers() {
        title = title.copy(files = null)
        files {
            assertEquals(listOf("Files", "", WRITTEN, tonight.title, before.title), names())
            press(before.title)
            assertEquals(listOf("Files", "Page e1"), names())
        }
        written.shelf = PaperShelf(persistentListOf(), whole = false)
        files {
            assertEquals(listOf("Files", ""), names(), "nobody knows yet")
            written.shelf = PaperShelf(persistentListOf())
            assertEquals(listOf("Files", "", "Empty"), names())
            write("boat")
            assertEquals(listOf("Files", "", "No matches"), names())
        }
    }

    @Test
    fun theButtonAndBackBothLeadToTheList() =
        files {
            press(tonight.title)
            assertEquals(listOf("Files", "Page e2"), names())
            press("Files")
            press(before.title)
            assertEquals(listOf("Files", "Page e1"), names())
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            assertTrue(WRITTEN in names())
        }

    @Test
    fun aSearchFindsHimAPaperByItsTitleAndByItsLines() =
        files {
            val found = { words: String -> write(words).let { names().drop(2) } }
            assertEquals(listOf(WRITTEN, before.title), found("first"))
            assertEquals(listOf(WRITTEN, tonight.title), found("gate"))
            assertEquals(listOf("Work", "Notes"), found("Notes"))
            assertEquals(listOf("No matches"), found("boat"))
            written.shelf = written.shelf.copy(whole = false)
            assertEquals(emptyList(), found("boat"), "it may stand on a paper that is still being read")
            written.shelf = written.shelf.copy(whole = true)
            assertTrue(WRITTEN in found(""))
        }

    /** As with the papers of the title. What he found in its name is on no line. */
    @Test
    fun whatHeHasFoundLeadsHimToItsLineAndAfterwardsItIsForgotten() {
        val memory = ToolMemory()
        val long = tonight.copy(lines = persistentListOf("Kit Who?", "Theo The gate.", "Kit Which gate?"))
        written.shelf = PaperShelf(persistentListOf(long, before))
        files(memory = memory) {
            write("gate")
            press(tonight.title)
            assertEquals("Page e2 at 2", names().last())
        }
        files(memory = memory) {
            assertEquals("Page e2 at 2", names().last())
            press("Files")
            press(tonight.title)
            assertEquals("Page e2", names().last())
            press("Files")
            write("second")
            press(tonight.title)
            assertEquals("Page e2", names().last())
        }
    }

    /** The save of the evenings before is still being read when he looks at the list. */
    @Test
    fun whatComesLateMovesNothing() {
        written.shelf = PaperShelf(persistentListOf(tonight), whole = false)
        files {
            val rows = { nodes().filter { it.texts().isNotEmpty() }.map { it.texts() to it.boundsInRoot } }
            val early = rows()
            written.shelf = PaperShelf(persistentListOf(tonight, before))
            assertEquals(early, rows().take(early.size))
            assertEquals(before.title, names().last())
        }
    }

    /** The settings, the library and an ended app take the phone away. Until his old paper has been read he waits at its page. */
    @Test
    fun thePaperLiesOpenWhenHeComesBack() {
        val memory = ToolMemory()
        files(memory = memory) { press(before.title) }
        written.shelf = PaperShelf(persistentListOf(tonight), whole = false)
        files(memory = memory) {
            assertEquals("Files", names().first())
            assertTrue(WRITTEN !in names(), "the list does not flash up: ${names()}")
            written.shelf = PaperShelf(persistentListOf(tonight, before))
            assertEquals(listOf("Files", "Page e1"), names())
            // On the phone of somebody else there is none of them.
            written.shelf = PaperShelf(persistentListOf())
            assertEquals(listOf("Files", "", "Work", "Notes"), names())
        }
    }

    @Test
    fun theWayOutAndEveryWordHaveTheirPlaceOnTheSmallestPhone() {
        val laid = mutableListOf<TextLayoutResult>()
        files(letters = 2f, laid = laid) {
            press(tonight.title)
            val way = named("Files").boundsInRoot
            assertTrue(way.height >= 48f && way.top >= 0f && way.bottom <= named("Page e2").boundsInRoot.top, "$way")
        }
        assertEquals(emptyList(), laid.filter { it.hasVisualOverflow }.map { it.layoutInput.text.text })
    }

    private fun files(
        papers: PlayPapers? = written,
        memory: ToolMemory? = null,
        letters: Float = 1f,
        laid: MutableList<TextLayoutResult> = mutableListOf(),
        check: PaperHand.() -> Unit,
    ) {
        title.playing(PaperSample.pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(OpContext.InApp(PaperSample.app.id)))
            run.advanceUntilIdle()
            val plugin = filesApp(session, title, PaperSample.pack, EmptyCoroutineContext)
            title.filesHost(session).use { host ->
                frames.mount { view ->
                    view.setContent {
                        CompositionLocalProvider(
                            LocalStudioLexicon provides Words.of("en"),
                            LocalPlayPapers provides papers,
                            LocalToolMemory provides memory,
                            LocalDensity provides Density(1f, letters),
                            LocalTextLayoutAudit provides { laid += it },
                        ) {
                            StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(PaperSample.app.id), host) }
                        }
                    }
                    PaperHand(frames, view).check()
                }
            }
        }
    }

    private companion object {
        const val WRITTEN = "Written down"
    }
}
