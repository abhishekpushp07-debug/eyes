package studio.apps.files

import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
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
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocumentSelectionTest {
    private val frames = ViewFrames()
    private val file = AssetId("notes")
    private val first = Target.Line(file, FIRST_LINE)
    private val second = Target.Line(file, SECOND_LINE)
    private val writes = mutableListOf<Target.Line>()
    private val attached = mutableListOf<Target>()
    private val board =
        object : ArgumentOffers {
            override fun offer(target: Target): () -> Boolean = { attached.add(target) }

            override fun message(
                thread: ThreadId,
                seq: Int,
            ): () -> Boolean = { error("Unexpected message offer") }
        }
    private var label = ""
    private var confirm = ""

    @Test
    fun movingToTheNextLineRetiresSaveBeforeAndAfterTheNextFrame() =
        document {
            select(first)
            val previous = lineActions(first).single()
            select(second)
            verifyIgnored(previous)
            val current = lineActions(second).single()
            verifyIgnored(previous)
            assertTrue(current())
            assertFalse(current())
            assertTrue(lineActions(second).isEmpty())
            assertEquals(listOf(second), writes)
        }

    @Test
    fun savingOneLineStillOffersSaveForTheNextLine() =
        document {
            select(first)
            assertTrue(lineActions(first).single().invoke())
            assertTrue(lineActions(first).isEmpty())
            assertEquals(listOf(first), writes)
            select(second)
            assertTrue(lineActions(second).single().invoke())
            assertTrue(lineActions(second).isEmpty())
            assertEquals(listOf(first, second), writes)
        }

    @Test
    fun acceptingAFileOfferCannotTurnItsRetainedSaveIntoAPersonalBookmark() {
        val accepted = mutableListOf<Target.Line>()
        val save = mutableStateOf<(Target.Line) -> Unit>({ accepted.add(it) })
        document(currentSave = save) {
            select(first)
            val offer = lineActions(first).single()
            assertTrue(offer())
            save.value = { writes.add(it) }
            val bookmark = lineActions(first).single()
            verifyIgnored(offer)
            assertTrue(bookmark())
            assertEquals(listOf(first), accepted)
            assertEquals(listOf(first), writes)
        }
    }

    @Test
    fun onlyTheNewLineCanBeAttachedToTheBoard() =
        document(LexKeys.ARGUMENT_USE, board) {
            replaceAndUse()
            assertEquals(listOf<Target>(second), attached)
        }

    @Test
    fun switchingLinesRetiresThePreviousUseButton() =
        document(LexKeys.EVIDENCE_USE) {
            replaceAndUse()
            assertTrue(lineActions(second).isEmpty())
        }

    @Test
    fun switchingLinesRetiresDelayedConfirmationBeforeAnotherFrame() {
        val answers = mutableListOf<Target>()
        document(LexKeys.EVIDENCE_USE, answer = { answers.add(it) }) {
            select(first)
            assertTrue(lineActions(first).single().invoke())
            nodes(SETTLED)
            val old = lineActions(first, confirm).single()
            select(second)
            val immediate = old()
            assertTrue(answers.isEmpty())
            val use = lineActions(second).single()
            assertFalse(old())
            assertTrue(answers.isEmpty())
            assertTrue(use())
            nodes(SETTLED)
            val current = lineActions(second, confirm).single()
            assertTrue(current())
            assertFalse(current())
            assertEquals(listOf<Target>(second), answers)
            assertFalse(immediate, "A superseded confirmation reported success before the next frame")
        }
    }

    @Test
    fun resumingRequiresAFreshSaveForTheSelectedLine() =
        document {
            select(first)
            verifyActionAfterPause(writes = writes) { lineActions(first).single() }
            assertTrue(lineActions(first).isEmpty())
            assertEquals(listOf(first), writes)
        }

    @Test
    fun resumingRequiresAFreshConfirmationForTheSelectedLine() {
        val answers = mutableListOf<Target>()
        document(LexKeys.EVIDENCE_USE, answer = answers::add) {
            select(first)
            assertTrue(lineActions(first).single().invoke())
            verifyActionAfterPause(writes = answers) {
                nodes(SETTLED)
                lineActions(first, confirm).single()
            }
            assertEquals(listOf<Target>(first), answers)
        }
    }

    private fun ComposeView.replaceAndUse() {
        select(first)
        val previous = lineActions(first).single()
        select(second)
        val current = lineActions(second).single()
        assertFalse(previous())
        assertTrue(attached.isEmpty())
        assertTrue(current())
        assertFalse(current())
    }

    @Test
    fun searchShowsTheLastLineEvenWhenThePageOutgrowsItsPaper() {
        val template = DocTemplates.resolve("typewriter")
        val rows = List(LONG_PAGE) { if (it == LONG_PAGE.dec()) "Last entry" else "Note $it" }
        val firstPage = TypedPage(template, listOf("Start"))
        val secondPage = TypedPage(template, listOf(rows.joinToString("\n")))
        val pages = persistentListOf(firstPage, secondPage)
        val location = DocumentLocation(LONG_PAGE.inc(), "Last")
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    label = Studio.lexicon.text(LexKeys.EVIDENCE_SAVE)
                    documentScreen(file, pages, DocumentActions(writes::add), location)
                }
            }
            val line = view.nodes(SETTLED).single { it.config.getOrNull(DocumentLineText) == rows.last() }
            assertTrue(line.boundsInRoot.height > ZERO)
            assertEquals(line.size.height.toFloat(), line.boundsInRoot.height)
            assertTrue(line.config[SemanticsActions.OnClick].action?.invoke() == true)
            val selected = view.nodes()
            val last = selected.single { it.config.getOrNull(DocumentLineText) == rows.last() }
            assertTrue(last.config[SemanticsProperties.Selected])
            assertEquals(line.size.height.toFloat(), last.boundsInRoot.height)
            val save =
                selected.single { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.text == label }
                }
            assertTrue(save.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(listOf(Target.Line(file, location.line)), writes)
        }
    }

    private fun verifyIgnored(previous: () -> Boolean) {
        val handled = previous()
        assertTrue(!handled)
        assertTrue(writes.isEmpty(), "A retained Save wrote a line after selection changed (handled=$handled)")
    }

    private fun document(
        action: String = LexKeys.EVIDENCE_SAVE,
        offers: ArgumentOffers? = null,
        currentSave: State<(Target.Line) -> Unit>? = null,
        answer: (Target) -> Unit = { error("Submitted without confirmation") },
        inspect: ComposeView.() -> Unit,
    ) {
        val pages = persistentListOf(TypedPage(DocTemplates.resolve("plain"), listOf("North", "South")))
        val saved = mutableStateOf(persistentSetOf<Int>())
        val save: (Target.Line) -> Unit = { line ->
            writes.add(line)
            saved.value = saved.value.adding(line.number)
        }
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = false) {
                    label = Studio.lexicon.text(action)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    val actions =
                        if (action == LexKeys.EVIDENCE_SAVE) {
                            DocumentActions(currentSave?.value ?: save, saved = saved.value)
                        } else {
                            DocumentActions(null, answer = answer)
                        }
                    CompositionLocalProvider(LocalArgumentLinks provides offers) {
                        documentScreen(file, pages, actions)
                    }
                }
            }
            view.inspect()
        }
    }

    private fun ComposeView.select(line: Target.Line) {
        val node = nodes().single { it.config.getOrNull(DocumentLineIndex) == line.number.dec() }
        assertTrue(node.config[SemanticsActions.OnLongClick].action?.invoke() == true)
    }

    private fun ComposeView.lineActions(
        line: Target.Line,
        text: String = label,
    ): List<() -> Boolean> {
        val visible = nodes()
        val selected = visible.single { it.config.getOrNull(SemanticsProperties.Selected) == true }
        assertEquals(line.number.dec(), selected.config[DocumentLineIndex])
        return visible
            .filter { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == text }
            }.map { checkNotNull(it.config[SemanticsActions.OnClick].action) }
    }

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
        val root = getChildAt(ZERO) as RootForTest
        return root.semanticsOwner.getAllSemanticsNodes(true).filter { !it.boundsInRoot.isEmpty }
    }

    private companion object {
        const val ZERO = 0
        const val FIRST_LINE = 1
        const val SECOND_LINE = 2
        const val LONG_PAGE = 80
        const val SETTLED = 36
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 4
        const val FRAME_MS = 16L
    }
}
