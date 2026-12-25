package studio.apps.evidence

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerRetirementTest {
    private var open by mutableStateOf(true)
    private val sent = mutableListOf<String>()
    private val pins = listOf(ProofPin(KEY, TITLE, SOURCE))
    private val picker = ProofPicker(pins, emptySet(), emptyList(), { open }, sent::add)
    private var closed = NONE
    private var chatFocused = false
    private lateinit var focus: FocusManager

    private fun mounted(check: (ComposeView) -> Unit) {
        withShell({
            StudioTheme(reduceMotion = true) {
                focus = LocalFocusManager.current
                picker.Layer(open, { closed++ }, quote = {}) {
                    Box(Modifier.fillMaxSize().onFocusChanged { chatFocused = it.isFocused }.focusable())
                }
            }
        }, check)
    }

    @Test
    fun closingTheEmptySearchReturnsKeyboardTraversalToChat() =
        mounted { view ->
            fun field() = view.shellNodes().single { it.config.contains(SemanticsProperties.EditableText) }
            assertTrue(assertNotNull(field().config[SemanticsActions.RequestFocus].action)())
            view.settleShell()
            assertTrue(field().config[SemanticsProperties.Focused])
            open = false
            view.settleShell()
            assertTrue(view.shellNodes().none { it.config.contains(SemanticsProperties.EditableText) })
            assertTrue(focus.moveFocus(FocusDirection.Next))
            view.settleShell()
            assertTrue(chatFocused)
            open = true
            view.settleShell()
            assertFalse(chatFocused)
            assertTrue(
                view.shellNodes().any {
                    it.config.getOrNull(SemanticsProperties.Focused) == true &&
                        it.config.contains(SemanticsProperties.Text)
                },
            )
        }

    @Test
    fun aTileFromAnEarlierOpeningCannotChooseForTheNewOne() =
        mounted { view ->
            fun choose(): () -> Boolean {
                val card =
                    view.shellNodes().first { node ->
                        node.config
                            .getOrNull(SemanticsProperties.ContentDescription)
                            .orEmpty()
                            .any { TITLE in it }
                    }
                return assertNotNull(card.config[SemanticsActions.OnClick].action)
            }
            val stale = choose()
            cycle(view)
            assertTrue(stale())
            assertTrue(sent.isEmpty())
            assertTrue(choose()())
            assertEquals(listOf(KEY), sent)
        }

    @Test
    fun aRetiredAccessibilityDismissCannotCloseANewOpening() =
        mounted { view ->
            fun dismiss() =
                assertNotNull(
                    view
                        .shellNodes()
                        .single {
                            it.config.contains(SemanticsActions.Dismiss)
                        }.config[SemanticsActions.Dismiss]
                        .action,
                )
            val stale = dismiss()
            cycle(view)
            assertTrue(stale())
            assertEquals(NONE, closed)
            assertTrue(dismiss()())
            assertEquals(ONCE, closed)
        }

    @Test
    fun aScrimPressReleasedWhileHiddenCannotDismiss() =
        mounted { view ->
            val start = SystemClock.uptimeMillis()
            view.touch(start, MotionEvent.ACTION_DOWN)
            open = false
            view.settleShell()
            view.touch(start, MotionEvent.ACTION_UP)
            view.settleShell()
            assertEquals(NONE, closed)
            open = true
            view.settleShell()
            val now = SystemClock.uptimeMillis()
            view.touch(now, MotionEvent.ACTION_DOWN)
            view.touch(now, MotionEvent.ACTION_UP)
            view.settleShell()
            assertEquals(ONCE, closed)
        }

    @Test
    fun changingTheVisibleInventoryDuringDismissalKeepsItsReplacementOnScreen() {
        var displayed by mutableStateOf(picker)
        var opens = NONE
        withShell({
            StudioTheme(reduceMotion = false) {
                displayed.Layer(true, { closed++ }, quote = {}, onOpened = { opens++ }) {}
            }
        }) { view ->
            fun dismiss() {
                val panel = view.shellNodes().single { it.config.contains(SemanticsActions.Dismiss) }
                assertFalse(panel.boundsInRoot.isEmpty)
                assertTrue(assertNotNull(panel.config[SemanticsActions.Dismiss].action)())
            }
            view.settleShell(SETTLED)
            dismiss()
            view.settleShell(MOVING)
            displayed = ProofPicker(pins, emptySet(), emptyList(), { true }, sent::add)
            view.settleShell(SETTLED)
            assertEquals(NONE, closed)
            assertEquals(ONCE, opens)
            dismiss()
            view.settleShell(SETTLED)
            assertEquals(ONCE, closed)
        }
    }

    private fun cycle(view: ComposeView) {
        open = false
        view.settleShell()
        open = true
        view.settleShell()
    }

    private fun ComposeView.touch(
        start: Long,
        action: Int,
    ) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, EDGE, EDGE, NONE)
        try {
            assertTrue(dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val KEY = "map"
        const val TITLE = "Station map"
        const val SOURCE = "Gallery"
        const val EDGE = 20f
        const val MOVING = 3
        const val SETTLED = 36
        const val NONE = 0
        const val ONCE = 1
    }
}
