package studio.ui.kit

import android.view.View.MeasureSpec
import androidx.compose.foundation.focusable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.Text
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class PreparedSheetFocusTest {
    private lateinit var manager: FocusManager
    private val page = FocusRequester()
    private val action = FocusRequester()
    private var onPage = false
    private var onAction = false

    @Test
    fun aParkedSheetRefusesRetainedRequestsAndKeyboardTraversal() {
        val frames = ViewFrames()
        val open = mutableStateOf(true)
        val sheet =
            BottomSheet("Tools") {
                Text("Find", Modifier.focusRequester(action).onFocusChanged { onAction = it.isFocused }.focusable())
            }
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    manager = LocalFocusManager.current
                    PreparedSheetHost(sheet, open.value, {}) {
                        Text("Page", Modifier.focusRequester(page).onFocusChanged { onPage = it.isFocused }.focusable())
                    }
                }
            }
            val bound = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
            view.measure(bound, bound)
            view.layout(ORIGIN, ORIGIN, SIDE, SIDE)
            frames.advance(SETTLED)
            action.requestFocus()
            assertTrue(onAction)
            page.requestFocus()
            assertTrue(onAction, "A covered page took focus from the open sheet")
            open.value = false
            frames.advance(SETTLED)
            page.requestFocus()
            assertTrue(onPage)
            action.requestFocus()
            assertTrue(onPage, "A retained request entered the parked sheet")
            for (direction in listOf(FocusDirection.Down, FocusDirection.Next)) {
                manager.moveFocus(direction)
                assertTrue(onPage, "Focus left the page on $direction")
            }
        }
    }

    @Test
    fun retainedDismissIsConsumedWithoutClosingTheReopenedSheet() {
        val frames = ViewFrames()
        val open = mutableStateOf(true)
        val sheet = BottomSheet("Tools") { Text("Find") }
        var dismissed = NONE
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    PreparedSheetHost(sheet, open.value, { dismissed++ }) { Text("Page") }
                }
            }
            val bound = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
            view.measure(bound, bound)
            view.layout(ORIGIN, ORIGIN, SIDE, SIDE)
            frames.advance(SETTLED)
            val previous = view.dismissAction()
            open.value = false
            frames.advance(SETTLED)
            assertTrue(previous())
            assertEquals(NONE, dismissed)
            open.value = true
            frames.advance(SETTLED)
            assertTrue(previous())
            assertEquals(NONE, dismissed)
            val current = view.dismissAction()
            assertTrue(current())
            assertEquals(ONCE, dismissed)
        }
    }

    private fun ComposeView.dismissAction(): () -> Boolean {
        val nodes = (getChildAt(ORIGIN) as RootForTest).semanticsOwner.getAllSemanticsNodes(false)
        val dismiss = SemanticsActions.Dismiss
        return checkNotNull(nodes.single { dismiss in it.config }.config[dismiss].action)
    }

    private companion object {
        const val NONE = 0
        const val ONCE = 1
        const val ORIGIN = 0
        const val SIDE = 360
        const val SETTLED = 64L
    }
}
