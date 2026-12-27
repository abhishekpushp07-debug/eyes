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
import androidx.compose.ui.platform.LocalFocusManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.Text
import studio.ui.testkit.ViewFrames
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

    private companion object {
        const val ORIGIN = 0
        const val SIDE = 360
        const val SETTLED = 64L
    }
}
