package studio.apps.evidence

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.Picker
import studio.apps.evidence.picker.PickerLayer
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerLifecycleTest {
    @Test
    fun selectingForAnUnrelatedQuoteCannotLockOutTheNextSwipe() {
        val keys = mutableListOf<String>()
        var open by mutableStateOf(true)
        val picker =
            ProofPicker(listOf(ProofPin(CHAT, CHAT, SHEET)), emptySet(), emptyList(), { open }) {
                keys += it
                open = false
            }
        withShell({
            StudioTheme(reduceMotion = true) { picker.Layer(open, {}, {}) {} }
        }) { view ->
            assertTrue(picker.choose(CHAT))
            view.settleShell()
            open = true
            view.settleShell()
            assertTrue(picker.choose(CHAT))
            assertEquals(listOf(CHAT, CHAT), keys)
        }
    }

    @Test
    fun retiringDuringEntryCancelsTheCompletionSignal() {
        var opened = NONE
        var owner by mutableStateOf<Picker?>(pickerFixture())
        var open by mutableStateOf(false)
        withShell({
            StudioTheme(reduceMotion = false) {
                PickerLayer(owner, open, dismiss = {}, onOpened = { opened++ }) {}
            }
        }) { view ->
            open = true
            view.settleShell(ONE)
            owner = null
            view.settleShell(SETTLE_FRAMES)
            assertEquals(NONE, opened)
            owner = pickerFixture()
            view.settleShell(SETTLE_FRAMES)
            assertEquals(ONE, opened)
        }
    }

    @Test
    fun onlyVisibleOpeningsReportCompletion() {
        var opened = NONE
        var owner by mutableStateOf<Picker?>(pickerFixture())
        var open by mutableStateOf(false)
        withShell({
            StudioTheme(reduceMotion = true) {
                PickerLayer(owner, open, dismiss = {}, onOpened = { opened++ }) {}
            }
        }) { view ->
            assertEquals(NONE, opened)
            open = true
            view.settleShell()
            assertEquals(ONE, opened)
            open = false
            view.settleShell()
            open = true
            view.settleShell()
            assertEquals(TWO, opened)
            owner = null
            view.settleShell()
            assertEquals(TWO, opened)
        }
    }

    @Test
    fun hiddenSheetLeavesPointerDeliveryWithTheConversation() {
        val model = pickerFixture()
        val tapped = mutableListOf<String>()
        var visible by mutableStateOf(false)
        withShell({
            StudioTheme(reduceMotion = true) {
                PickerLayer(model, visible, dismiss = {}) {
                    Box(Modifier.fillMaxSize().clickable { tapped.add(CHAT) })
                }
            }
        }) { view ->
            view.tap()
            assertEquals(listOf(CHAT), tapped)
            visible = true
            view.settleShell()
            view.tap()
            assertEquals(listOf(CHAT), tapped)
            visible = false
            view.settleShell()
            view.tap()
            assertEquals(listOf(CHAT, CHAT), tapped)
        }
    }

    private fun ComposeView.tap() {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, POINTER, POINTER, NO_META)
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
        }
        settleShell()
    }

    @Test
    fun hiddenPreparationLeavesBackWithChatAndRejectsAnOldHandler() {
        val sent = mutableListOf<String>()
        val events = mutableListOf<String>()
        val model = pickerFixture(deliver = sent::add)
        var visible by mutableStateOf(false)
        val close = {
            events += SHEET
            visible = false
        }
        withShell({
            StudioTheme(reduceMotion = true) {
                PickerLayer(model, visible, close) { BackHandler { events += CHAT } }
            }
        }) { view ->
            val back = (view.context as ComponentActivity).onBackPressedDispatcher
            back.onBackPressed()
            assertEquals(listOf(CHAT), events)
            visible = true
            view.settleShell()
            val target =
                view.shellNodes().first { node ->
                    node.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
                        .any { " 59," in it }
                }
            val click = assertNotNull(target.config[SemanticsActions.OnClick].action)
            back.onBackPressed()
            view.settleShell()
            assertEquals(listOf(CHAT, SHEET), events)
            assertTrue(click())
            assertTrue(sent.isEmpty())
            assertTrue(view.shellNodes().none { it.config.contains(SemanticsProperties.EditableText) })
            back.onBackPressed()
            assertEquals(listOf(CHAT, SHEET, CHAT), events)
        }
    }
}

private const val CHAT = "chat"
private const val SHEET = "sheet"

private const val SETTLE_FRAMES = 12
private const val POINTER = 25f
private const val NO_META = 0

private const val NONE = 0
private const val ONE = 1
private const val TWO = 2
