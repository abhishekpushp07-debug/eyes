package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.configureSearchInput
import studio.ui.phone.shell.ghostKeyboard
import studio.ui.phone.shell.homePill
import studio.ui.phone.shell.searchInsets
import studio.ui.phone.shell.shellLayers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Simulated insets and pointer coordinates are in pixels at mdpi.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShellInputTest {
    private val controller = ShellController(PhoneUiState<String>(locked = false), {}, {}, {})
    private val inset = mutableIntStateOf(0)
    private var hidden = 0
    private var ghostHeight = 0
    private var bottom = 0f
    private var height = 0f
    private val keyboard =
        object : SoftwareKeyboardController {
            override fun show() = Unit

            override fun hide() {
                hidden++
                inset.intValue = 0
            }
        }

    @Composable
    private fun searchPage() {
        CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
            searchInsets(WindowInsets(bottom = inset.intValue)) { padding, visible ->
                Column(
                    padding.fillMaxSize().verticalScroll(rememberScrollState(), reverseScrolling = true),
                ) {
                    Spacer(Modifier.height(1200.dp))
                    if (!visible) BasicText("Decorative keys")
                    Box(Modifier.onSizeChanged { ghostHeight = it.height }) {
                        ghostKeyboard(GhostKeys("Space", Color.Gray, Color.Red, Color.Black, false)) { null }
                    }
                    AndroidView(
                        factory = { EditText(it).apply { configureSearchInput(this) } },
                        modifier =
                            Modifier.fillMaxWidth().height(56.dp).onGloballyPositioned {
                                val bounds = it.boundsInRoot()
                                bottom = bounds.bottom
                                height = bounds.height
                            },
                    )
                }
            }
        }
    }

    @Test
    fun firstBackDismissesTheImeWithoutPoppingTheSearchRoute() {
        val slots = ShellSlots<String>({}, { BasicText("Home") }, { searchPage() }, {}, {})
        controller.dispatch(PhoneAction.OpenApp(fixtureApp, "Search"))
        val start = controller.state
        withShell({ shellLayers(controller::state, slots, controller::back) }) { view ->
            for (step in listOf(64, 170, 300)) {
                inset.intValue = step
                view.settleShell()
                assertTrue("Decorative keys" !in view.shellText())
                assertEquals(0, ghostHeight)
                assertEquals(56f, height)
                assertEquals(view.height.toFloat() - step, bottom)
            }
            val back = (view.context as ComponentActivity).onBackPressedDispatcher
            back.onBackPressed()
            view.settleShell()
            assertEquals(1, hidden)
            assertSame(start, controller.state)
            assertTrue("Decorative keys" in view.shellText())
            assertTrue(ghostHeight > 0)
            back.onBackPressed()
            view.settleShell()
            assertEquals<PhoneRoute<String>>(PhoneRoute.Home, controller.state.current)
            assertEquals(1, hidden)
        }
    }

    @Test
    fun thePillOnlyHandlesAnUpwardSwipeOnce() {
        var homes = 0
        controller.dispatch(PhoneAction.OpenApp(fixtureApp, "Detail"))
        val start = controller.state
        withShell({
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                homePill("Home", Color.White) {
                    homes++
                    controller.dispatch(PhoneAction.Home)
                }
            }
        }) { view ->
            val pill =
                view.shellNodes().single {
                    it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf("Home")
                }
            assertEquals("Home", pill.config[SemanticsActions.OnClick].label)
            view.dragPill(60f, -12f)
            view.dragPill(0f, 24f)
            assertSame(start, controller.state)
            assertEquals(0, homes)
            view.dragPill(0f, -40f)
            assertEquals<PhoneRoute<String>>(PhoneRoute.Home, controller.state.current)
            assertEquals(1, homes)
        }
    }

    private fun ComposeView.dragPill(
        dx: Float,
        dy: Float,
    ) {
        val start = SystemClock.uptimeMillis()
        val actions =
            listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
        for ((index, action) in actions.withIndex()) {
            val event =
                MotionEvent.obtain(
                    start,
                    start + 16L * index,
                    action,
                    width / 2f + index * dx,
                    height - 24f + index * dy,
                    0,
                )
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        settleShell()
    }
}
