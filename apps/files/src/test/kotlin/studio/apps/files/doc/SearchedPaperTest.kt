package studio.apps.files.doc

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Lexicons
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import studio.script.model.story.Excerpt
import studio.script.model.story.Excerpts
import studio.script.model.words.P63Words
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The sizes of a small screen and of a paper that does not fit on it.
internal class SearchedPaperTest {
    private val frames = ViewFrames()
    private val file = AssetId("book")
    private val words = Lexicons.defaults

    @Test
    fun aWordThreePagesAwayStandsOnTheScreenAndStaysWhenTheFieldIsEmptied() =
        opened(pages(5)) { view ->
            assertEquals(null, view.line("row 4.20"))
            view.look("lantern")
            assertTrue(view.stands("row 2.15 lantern"), "The first place")
            view.press(P63Words.FIND_NEXT)
            assertTrue(view.stands("row 4.20 lantern"), "The second place, two pages further")
            view.look("")
            assertTrue(view.stands("row 4.20 lantern"), "The page stays")
        }

    @Test
    fun whoeverCameInInTheMiddleIsNotThrownBackThereByAnEmptyField() =
        opened(pages(5), opening = DocumentLocation(35, "row 1.4")) { view ->
            assertTrue(view.stands("row 1.4"), "Where he came in")
            view.look("lantern")
            assertTrue(view.stands("row 2.15 lantern"))
            view.look("")
            assertTrue(view.stands("row 2.15 lantern"), "Where the search has led")
        }

    @Test
    fun aSingleSheetHasNoStripAndAnExcerptHasOne() {
        opened(pages(1)) { view -> assertTrue(view.nodes().none { SemanticsActions.SetText in it.config }) }
        opened(pages(1), excerpt = true) { view ->
            assertEquals(
                1,
                view.nodes().count {
                    SemanticsActions.SetText in
                        it.config
                },
            )
        }
    }

    private fun pages(count: Int): List<TypedPage> =
        List(count) { page ->
            val lines = List(30) { "row $page.$it" + if (page to it in setOf(2 to 15, 4 to 20)) " lantern" else "" }
            TypedPage(DocTemplates.resolve("typewriter"), listOf(lines.joinToString("\n")))
        }

    private fun opened(
        pages: List<TypedPage>,
        excerpt: Boolean = false,
        opening: DocumentLocation? = null,
        look: (ComposeView) -> Unit,
    ) {
        val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
        val part = Excerpts(listOf(Excerpt(file, pages = 90)))
        val tables = if (excerpt) mapOf(Excerpts.TABLE.name to Excerpts.TABLE.encode(part)) else emptyMap()
        val title =
            TitlePack(
                manifest,
                Cast(emptyList(), emptyList()),
                emptyMap(),
                CatalogEntry.from(manifest),
                emptyMap(),
                emptyMap(),
                false,
                tables = tables,
            )
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = false) {
                    searchedPaper(
                        SearchedPaper(title, file, pages.toPersistentList()),
                        EmptyCoroutineContext,
                        DocumentActions(null),
                        opening,
                    )
                }
            }
            look(view)
        }
    }

    private fun ComposeView.look(text: String) {
        val field = nodes().single { SemanticsActions.SetText in it.config }
        assertTrue(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(text)) == true)
        nodes()
    }

    private fun ComposeView.press(name: String) {
        val button =
            nodes().single {
                words.text(name) in
                    it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.line(text: String): SemanticsNode? =
        nodes().firstOrNull { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == text }
        }

    /** Wholly inside the window, not only drawn somewhere. */
    private fun ComposeView.stands(text: String): Boolean {
        val bounds = line(text)?.boundsInRoot ?: return false
        return bounds.height > 0 && bounds.top >= 0 && bounds.bottom <= HEIGHT
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(24) {
            frames.advance(16)
            measure(
                MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(0, 0, 360, HEIGHT)
            (getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        const val HEIGHT = 640
    }
}
