package studio.apps.evidence

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.PickerLayer
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerOpeningTest {
    @Test
    fun reducedMotionIsReadyInOneFrame() = checkOpening(reduced = true)

    @Test
    fun animatedSheetIsReadyOnItsFirstCompletedFrame() = checkOpening(reduced = false)

    @Test
    fun gridFitsTheResizedHostOnRevealAndWhileOpen() {
        val owner = pickerFixture()
        var open by mutableStateOf(false)
        withShell({
            StudioTheme(reduceMotion = true) {
                PickerLayer(owner, open, dismiss = {}) {}
            }
        }) { view ->
            view.resizeShell(view.width, SHORT)
            open = true
            view.settleShell(ONE)
            assertEquals(SHORT_GRID, view.gridHeight())
            view.resizeShell(view.width, TALL)
            assertEquals(TALL_GRID, view.gridHeight())
        }
    }

    private fun ComposeView.gridHeight(): Int =
        shellNodes()
            .single {
                it.config.contains(SemanticsProperties.VerticalScrollAxisRange) &&
                    it.config.contains(SemanticsActions.ScrollToIndex)
            }.size.height

    private fun checkOpening(reduced: Boolean) {
        val sent = mutableListOf<String>()
        val owner = pickerFixture(shown = setOf(DISABLED), deliver = sent::add)
        var open by mutableStateOf(false)
        var completed = NONE
        withShell({
            StudioTheme(reduceMotion = reduced) {
                PickerLayer(owner, open, dismiss = {}, onOpened = { completed++ }) {}
            }
        }) { view ->
            assertEquals(NONE, completed)
            open = true
            view.settleShell(ONE)
            if (!reduced) {
                assertEquals(NONE, completed)
                repeat(ENTRY_LIMIT) {
                    if (completed == NONE) view.settleShell(ONE)
                }
            }
            assertEquals(ONE, completed)
            // Reading the laid-out tree must not dispatch another display frame.
            val visible = view.shellNodes().filterNot { it.boundsInRoot.isEmpty }
            checkHeadingAndCount(visible)
            checkDisabled(visible)
            val field = visible.single { it.config.contains(SemanticsProperties.EditableText) }
            val type = assertNotNull(field.config[SemanticsActions.SetText].action)
            val card = visible.single { " $ENABLED," in it.description() }
            assertFalse(card.config.contains(SemanticsProperties.Disabled))
            val choose = assertNotNull(card.config[SemanticsActions.OnClick].action)
            // The newest pin matches by description, even before the next filtered layout.
            assertTrue(type(AnnotatedString(FILTER)))
            assertEquals(FILTER, owner.query)
            assertTrue(choose())
            assertTrue(choose())
            assertEquals(listOf(ENABLED), sent)
        }
    }

    private fun checkHeadingAndCount(visible: List<SemanticsNode>) {
        val words = Lexicons.defaults
        val heading = visible.single { it.config.getOrNull(SemanticsProperties.Focused) == true }
        assertEquals(words.text(LexKeys.EVIDENCE_PICKER_TITLE), heading.config[SemanticsProperties.Text].single().text)
        val count = words.text(LexKeys.EVIDENCE_PICKER_COUNT, "count" to PIN_COUNT.toString())
        assertTrue(
            visible.any {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == count
            },
        )
    }

    private fun checkDisabled(visible: List<SemanticsNode>) {
        val marked = Lexicons.defaults.text(LexKeys.EVIDENCE_ALREADY_SHOWN)
        val cards = visible.filter { " $DISABLED," in it.description() }
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all { it.config.contains(SemanticsProperties.Disabled) && marked in it.description() })
    }

    private fun SemanticsNode.description(): String =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    private companion object {
        const val ENABLED = "59"
        const val NONE = 0
        const val ONE = 1
        const val ENTRY_LIMIT = 12
        const val SHORT = 450
        const val SHORT_GRID = 225
        const val TALL = 915
        const val TALL_GRID = 458
    }
}
