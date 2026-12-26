package studio.apps.files

import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.DocumentLineIndex
import studio.apps.files.doc.DocumentLineText
import studio.apps.files.doc.DocumentLocation
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocumentToolbarTest {
    private val frames = ViewFrames()
    private val file = AssetId("notes")
    private val line = Target.Line(file, LONG_PAGE)
    private val longLabel =
        "Confirm the selected entry from the document and send this answer with the supporting evidence"
    private val words = Lexicons.layered(mapOf(LexKeys.DECISION_CONFIRM to longLabel)).value
    private val answers = mutableListOf<Target>()

    @Test
    fun growingFromUseToConfirmKeepsTheWholeSelectedLine() {
        withSelection(SINGLE_PAGE) { it.confirmSelection() }
    }

    @Test
    fun toolbarGrowthLeavesOtherPagesStillAndProtectsTheSelectionOnReturn() {
        withSelection(PAGE_COUNT) { view ->
            // Leave the original page far enough behind for its rows to be reused.
            for (page in PAGE_STEP..OTHER_PAGE step PAGE_STEP) view.jump(page)
            val before = view.alignLastLine(OTHER_PAGE).readingOffset()
            assertEquals(before, view.showConfirm().readingOffset())

            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            view.nodes(SETTLED)
            assertTrue(answers.isEmpty())
            view.jump(ZERO)
            view.alignLastLine(ZERO)
            view.confirmSelection()
        }
    }

    private fun withSelection(
        count: Int,
        check: (ComposeView) -> Unit,
    ) {
        val template = DocTemplates.resolve("typewriter")
        val pages = List(count) { page -> TypedPage(template, List(LONG_PAGE) { label(page, it) }) }.toPersistentList()
        val location = DocumentLocation(LONG_PAGE, "Note")
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalStudioLexicon provides words) {
                        documentScreen(file, pages, DocumentActions(null, answer = answers::add), location)
                    }
                }
            }
            val last = view.nodes(SETTLED).single { it.config.getOrNull(DocumentLineText) == label(ZERO) }
            assertTrue(last.config[SemanticsActions.OnLongClick].action?.invoke() == true)
            check(view)
        }
    }

    private fun label(
        page: Int,
        index: Int = LONG_PAGE.dec(),
    ): String = "Note $page-$index"

    private fun List<SemanticsNode>.viewport() = single { SemanticsActions.ScrollToIndex in it.config }

    private fun List<SemanticsNode>.readingOffset(): Float {
        assertTrue(none { it.config.getOrNull(SemanticsProperties.Selected) == true })
        val marker = single { it.config.getOrNull(DocumentLineText) == label(OTHER_PAGE, READING_INDEX) }
        return marker.boundsInRoot.top - viewport().boundsInRoot.top
    }

    private fun ComposeView.jump(page: Int) {
        val list = nodes().viewport()
        assertTrue(list.config[SemanticsActions.ScrollToIndex].action?.invoke(page) == true)
        nodes(SETTLED)
    }

    private fun ComposeView.alignLastLine(page: Int): List<SemanticsNode> {
        // The last line may start below the viewport. Scroll its actual bottom to the visible edge.
        val all = allNodes()
        val list = all.viewport()
        val last = all.single { it.config.getOrNull(DocumentLineText) == label(page) }
        val bottom =
            last.layoutInfo.coordinates
                .localToRoot(Offset(ZERO.toFloat(), last.size.height.toFloat()))
                .y
        val shift = bottom - list.boundsInRoot.bottom
        assertTrue(list.config[SemanticsActions.ScrollBy].action?.invoke(ZERO.toFloat(), shift) == true)
        val shown = nodes(SETTLED)
        val placed = shown.single { it.config.getOrNull(DocumentLineText) == label(page) }
        assertEquals(placed.size.height.toFloat(), placed.boundsInRoot.height)
        assertEquals(shown.viewport().boundsInRoot.bottom, placed.boundsInRoot.bottom)
        return shown
    }

    private fun ComposeView.showConfirm(): List<SemanticsNode> {
        val before = nodes().viewport().boundsInRoot.top
        assertTrue(action(words.text(LexKeys.EVIDENCE_USE)).invoke())
        val shown = nodes()
        assertTrue(shown.viewport().boundsInRoot.top > before)
        return shown
    }

    private fun ComposeView.confirmSelection() {
        val selected = showConfirm().single { it.config.getOrNull(SemanticsProperties.Selected) == true }
        assertEquals(line.number.dec(), selected.config[DocumentLineIndex])
        assertEquals(label(ZERO), selected.config[DocumentLineText])
        assertEquals(selected.size.height.toFloat(), selected.boundsInRoot.height)
        nodes(SETTLED)
        assertTrue(action(longLabel).invoke())
        assertEquals(listOf<Target>(line), answers)
    }

    private fun ComposeView.action(text: String): () -> Boolean {
        val button =
            nodes().single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == text }
            }
        return checkNotNull(button.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.allNodes(): List<SemanticsNode> =
        (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)

    private fun ComposeView.nodes(count: Int = FRAMES): List<SemanticsNode> {
        repeat(count) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return allNodes().filter { !it.boundsInRoot.isEmpty }
    }

    private companion object {
        const val ZERO = 0
        const val LONG_PAGE = 80
        const val SINGLE_PAGE = 1
        const val PAGE_COUNT = 12
        const val PAGE_STEP = 2
        const val OTHER_PAGE = 6
        const val READING_INDEX = 72
        const val SETTLED = 36
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 4
        const val FRAME_MS = 16L
    }
}
