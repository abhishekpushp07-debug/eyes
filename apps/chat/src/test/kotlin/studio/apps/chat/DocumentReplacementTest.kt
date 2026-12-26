package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.docCardView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic page counts and filename length.
class DocumentReplacementTest {
    private val opened = mutableListOf<DocCard>()
    private val first = DocCard("A".repeat(90) + ".txt", 1, "Text", "One\nTwo\nThree")

    @Test
    fun largeTextKeepsTheSuffixAndWholeSpokenFilename() {
        val card = DocCard("👩🏽‍💻\n" + "a\u0308".repeat(50) + ".txt", 1, "Text")
        withConversation(ChatViewport(scale = 2f), {
            docCardView(card) { opened.add(it) }
        }) { view ->
            assertTrue(card.fileName in view.mediaLabels(merged = true))
            val title =
                view.mediaNodes().single { node ->
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == card.fileName } == true
                }
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(title.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
            val line = layouts.single()
            assertFalse(line.hasVisualOverflow)
            val shown = line.layoutInput.text.text
            assertFalse('\n' in shown)
            assertTrue(shown.startsWith("👩🏽‍💻") && shown.endsWith(".txt") && '…' in shown)
            TimelineFinger(view, title.boundsInRoot.center).lift()
            assertEquals(listOf(card), opened)
        }
    }

    @Test
    fun fullNameAndTwoPreviewLinesAreReplacedWithoutRetargetingAnOldOpen() {
        val second = DocCard("New.txt", 2, "Text", "Replacement")
        val current = mutableStateOf(first)
        withConversation(content = {
            docCardView(current.value) { opened.add(it) }
        }) { view ->
            val old = view.open()
            assertTrue(first.fileName in view.mediaLabels())
            assertTrue("One\nTwo" in view.mediaLabels())
            assertTrue(view.mediaLabels().any { "1 page" in it })
            assertTrue(old())
            current.value = second
            view.layoutChat()
            assertTrue("New.txt" in view.mediaLabels())
            assertTrue("Replacement" in view.mediaLabels())
            assertTrue(view.mediaLabels().any { "2 pages" in it })
            assertFalse(first.fileName in view.mediaLabels())
            assertFalse(old())
            assertTrue(view.open()())
            assertEquals(listOf(first, second), opened)
        }
    }

    @Test
    fun unmountingTheDocumentRetiresItsScreenReaderAction() {
        val shown = mutableStateOf(true)
        withConversation(content = {
            if (shown.value) docCardView(first) { opened.add(it) }
        }) { view ->
            val old = view.open()
            shown.value = false
            view.layoutChat()
            assertFalse(old())
            assertTrue(opened.isEmpty())
        }
    }

    private fun ComposeView.open() =
        mediaNodes(true).firstNotNullOf {
            it.config.getOrNull(SemanticsActions.OnClick)?.action
        }
}
