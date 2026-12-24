package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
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
