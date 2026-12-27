package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.answerLine
import studio.ui.phone.plugin.rememberAnswerPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AnswerPromptTest {
    private lateinit var prompt: AnswerPrompt
    private var source by mutableStateOf(FIRST)
    private var showing by mutableStateOf(true)
    private val answers = mutableListOf<String>()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun narrowPreviewShowsTheSelectedFirstWordAndKeepsTheFullSpokenPrompt() {
        var scale by mutableFloatStateOf(NORMAL)
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(MDPI, scale)) {
                StudioTheme {
                    val selection = rememberAnswerPrompt()
                    SideEffect { prompt = selection }
                    selection.Show()
                }
            }
        }) { view ->
            view.resizeShell(NARROW_WIDTH, HEIGHT)
            assertEquals("Answer with this? Red", view.visibleOffer("Red", NORMAL))
            val clipped = view.visibleOffer("Blue square in the middle of the second row", NORMAL)
            assertTrue(clipped.startsWith("Answer with this? Blue") && clipped.endsWith("…"))
            scale = DOUBLE
            for (word in listOf("Red", "Blue")) {
                val visible = view.visibleOffer("$word square in the middle of the second row", DOUBLE)
                assertTrue(word in visible)
            }
        }
    }

    private fun ComposeView.visibleOffer(
        item: String,
        scale: Float,
    ): String {
        offer(item)
        val full = "Answer with this? $item"
        val preview =
            shellNodes().single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == full
            }
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(preview.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        val layout = layouts.single()
        assertEquals(scale, layout.layoutInput.density.fontScale)
        assertEquals(ONE_LINE, layout.lineCount)
        assertFalse(layout.hasVisualOverflow)
        assertFalse(layout.isLineEllipsized(FIRST_LINE))
        return layout.layoutInput.text.text
            .take(layout.getLineEnd(FIRST_LINE, visibleEnd = true))
    }

    @Test
    fun aRetainedConfirmationCannotClickADetachedDocumentLine() =
        mounted { view ->
            val first = view.offer(FIRST)
            source = SECOND
            view.settleShell()
            val second = view.offer(SECOND)
            assertFalse(first())
            assertTrue(answers.isEmpty())
            assertTrue(prompt.visible)
            assertTrue(second())
            assertFalse(second())
            view.settleShell()
            assertFalse(second())
            assertFalse(prompt.visible)
            assertEquals(listOf(SECOND), answers)
        }

    @Test
    fun identicalPreviewOnTheSamePromptStillRequiresANewConfirmation() =
        mounted { view ->
            val previous = view.offer(FIRST)
            prompt.select(FIRST) { answers.add(SECOND) }
            assertFalse(previous())
            view.settleShell()
            val disabled = view.confirmation(enabled = false)
            assertFalse(disabled())
            view.settleShell(AFTER_DOUBLE_TAP)
            assertFalse(disabled())
            assertFalse(previous())
            assertTrue(answers.isEmpty())
            assertTrue(view.confirmation(enabled = true)())
            assertEquals(listOf(SECOND), answers)
        }

    @Test
    fun backRetiresTheCapturedActionBeforeAndAfterTheRowLeaves() =
        mounted { view ->
            val confirm = view.offer(FIRST)
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            assertFalse(confirm())
            view.settleShell()
            assertFalse(confirm())
            assertFalse(prompt.visible)
            assertTrue(answers.isEmpty())
        }

    @Test
    fun returningToTheSameOfferDoesNotReviveAnActionFromItsPreviousRow() =
        mounted { view ->
            val old = view.offer(FIRST)
            showing = false
            view.settleShell()
            assertFalse(old())
            assertTrue(prompt.visible)
            showing = true
            view.settleShell(AFTER_DOUBLE_TAP)
            assertFalse(old())
            assertTrue(answers.isEmpty())
            assertTrue(view.confirmation(enabled = true)())
            assertEquals(listOf(FIRST), answers)
        }

    @Test
    fun aSharedLabelCannotRetargetAnOldComparisonAction() {
        withShell({
            val point = source
            answerLine("Use this point?", "Confirm", TextStyle.Default, enabled = true) {
                answers.add(point)
            }
        }) { view ->
            val first = view.confirmation(enabled = true)
            source = SECOND
            view.settleShell()
            assertFalse(first())
            assertTrue(answers.isEmpty())
            assertTrue(view.confirmation(enabled = true)())
            assertEquals(listOf(SECOND), answers)
        }
    }

    @Test
    fun reenablingTheSameComparisonDoesNotReviveAnEarlierPress() {
        var enabled by mutableStateOf(true)
        val submit: () -> Unit = { answers.add(FIRST) }
        withShell({
            answerLine("Use this point?", "Confirm", TextStyle.Default, enabled, submit)
        }) { view ->
            val first = view.confirmation(enabled = true)
            enabled = false
            view.settleShell()
            val disabled = view.confirmation(enabled = false)
            assertFalse(first())
            enabled = true
            view.settleShell()
            assertFalse(first())
            assertFalse(disabled())
            assertTrue(answers.isEmpty())
            assertTrue(view.confirmation(enabled = true)())
            assertEquals(listOf(FIRST), answers)
        }
    }

    @Test
    fun changedSelectionRejectsTheOldConfirmationBeforeTheNextFrame() {
        var attempts = NO_ATTEMPTS
        withShell({
            StudioTheme {
                val selected = source
                key(selected) {
                    val selection = rememberAnswerPrompt()
                    SideEffect { prompt = selection }
                    if (selection.visible) selection.Show { source == selected }
                }
            }
        }) { view ->
            view.resizeShell(WIDTH, HEIGHT)
            prompt.select(FIRST) {
                attempts++
                if (source == FIRST) answers.add(FIRST)
            }
            view.settleShell(AFTER_DOUBLE_TAP)
            val old = view.confirmation(enabled = true)
            source = SECOND
            val accepted = old()
            assertTrue(answers.isEmpty())
            assertFalse(accepted)
            assertEquals(NO_ATTEMPTS, attempts)
            assertTrue(prompt.visible)

            view.settleShell()
            assertFalse(old())
            val fresh = view.offer(SECOND)
            assertFalse(old())
            assertTrue(fresh())
            assertFalse(fresh())
            assertEquals(listOf(SECOND), answers)
        }
    }

    private fun mounted(check: (ComposeView) -> Unit) {
        withShell({
            StudioTheme {
                key(source) {
                    val selection = rememberAnswerPrompt()
                    SideEffect { prompt = selection }
                    if (showing && selection.visible) selection.Show()
                }
            }
        }) { view ->
            view.resizeShell(WIDTH, HEIGHT)
            check(view)
        }
    }

    private fun ComposeView.offer(line: String): () -> Boolean {
        prompt.select(line) { answers.add(line) }
        settleShell(AFTER_DOUBLE_TAP)
        assertTrue("Answer with this? $line" in shellText())
        return confirmation(enabled = true)
    }

    private fun ComposeView.confirmation(enabled: Boolean): () -> Boolean {
        val node = shellNodes().single { it.config.contains(SemanticsActions.OnClick) }
        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        assertEquals("Confirm", node.config[SemanticsProperties.Text].single().text)
        assertEquals(!enabled, node.config.contains(SemanticsProperties.Disabled))
        val bounds = node.boundsInRoot
        assertTrue(bounds.width >= TARGET_PX && bounds.height >= TARGET_PX)
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        assertFalse(layouts.single().hasVisualOverflow)
        return checkNotNull(node.config[SemanticsActions.OnClick].action)
    }

    private companion object {
        const val NO_ATTEMPTS = 0
        const val FIRST = "Line one"
        const val SECOND = "Line two"
        const val TARGET_PX = 48f
        const val MDPI = 1f
        const val NORMAL = 1f
        const val DOUBLE = 2f
        const val NARROW_WIDTH = 320
        const val FIRST_LINE = 0
        const val ONE_LINE = 1
        const val WIDTH = 360
        const val HEIGHT = 640
        const val AFTER_DOUBLE_TAP = 28
    }
}
