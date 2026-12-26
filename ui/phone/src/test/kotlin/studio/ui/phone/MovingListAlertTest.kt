package studio.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.trackDesktopList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Pixel coordinates and frame steps are measured at 412 × 915 mdpi.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MovingListAlertTest {
    private val app = AppId("chat")
    private val home = PhoneUiState<AppRoute>(locked = false)
    private val inbox = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app)))
    private var state by mutableStateOf(home)
    private var showing by mutableStateOf(true)
    private var marked by mutableStateOf(true)
    private val progress = Animatable(0f)
    private val motion =
        WindowMotion({ Rect(34f, 710f, 90f, 766f) }, MotionTokens.Default.appOpen.spec, false, progress)

    @Composable
    private fun page() {
        phonePage(state.pageLayout(), {
            if (showing) Box(Modifier.fillMaxWidth().height(150.dp).testTag("notice"))
        }, Modifier.fillMaxSize()) {
            appWindow(state == inbox, motion, launcher = {
                Box(Modifier.fillMaxWidth().height(48.dp).testTag("grid"))
            }) {
                trackDesktopList(currentIsRoot = true)
                Column(Modifier.fillMaxSize()) {
                    if (marked) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .reportPhoneHeader()
                                .height(48.dp)
                                .testTag("header"),
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(72.dp).testTag("row"))
                }
            }
        }
    }

    @Test
    fun theSlotStaysBetweenHeaderAndFirstRowUntilTheWindowLeaves() {
        withShell({ page() }) { view ->
            val origin = view.bounds("notice")
            state = inbox
            view.checkMovingList()
            view.settleShell(40)
            val parked = view.bounds("notice")
            state = home
            view.settleShell(1)
            assertEquals(parked, view.bounds("notice"))
            view.checkMovingList()
            view.settleShell(40)
            assertEquals(origin, view.bounds("notice"))
        }
    }

    @Test
    fun expiryDoesNotJumpToTheIconMidFlightOrPinLaterTrips() {
        withShell({ page() }) { view ->
            state = inbox
            view.checkMovingList()
            val anchored = view.bounds("header")
            showing = false
            view.settleShell(3)
            assertTrue(progress.value in 0.01f..0.99f)
            assertEquals(anchored, view.bounds("header"))
            assertEquals(anchored.bottom, view.bounds("row").top)
            view.settleShell(40)
            state = home
            view.settleShell(6)
            assertTrue(view.bounds("header").top > anchored.top)
        }
    }

    @Test
    fun headerlessWindowKeepsItsFirstRowBelowTheAlertDuringTravelAndHeaderChanges() {
        marked = false
        withShell({ page() }) { view ->
            val origin = view.bounds("notice")
            state = inbox
            view.settleShell(6)
            assertTrue(progress.value in 0.01f..0.99f)
            assertEquals(origin.bottom, view.bounds("row").top)
            view.settleShell(40)
            marked = true
            view.settleShell(1)
            assertEquals(view.bounds("header").bottom, view.bounds("notice").top)
            assertEquals(view.bounds("notice").bottom, view.bounds("row").top)
            marked = false
            view.settleShell(1)
            assertEquals(origin.bottom, view.bounds("row").top)

            view.resizeShell(412, 198)
            assertEquals(origin.bottom, view.bounds("row").top)
            assertEquals(48f, view.bounds("row").height)
            view.resizeShell(412, 197)
            assertEquals(0f, view.bounds("row").top)
            assertTrue(
                view.shellNodes().none {
                    it.config.getOrNull(SemanticsProperties.TestTag) == "notice" &&
                        it.layoutInfo.isPlaced
                },
            )
            view.resizeShell(412, 915)
            assertEquals(origin, view.bounds("notice"))
            assertEquals(origin.bottom, view.bounds("row").top)

            state = home
            view.settleShell(6)
            assertTrue(progress.value in 0.01f..0.99f)
            assertEquals(origin.bottom, view.bounds("row").top)
            assertEquals(0f, view.bounds("grid").top)
            view.settleShell(40)
            assertEquals(0f, view.bounds("grid").top)
            assertEquals(origin, view.bounds("notice"))
        }
    }

    private fun ComposeView.checkMovingList() {
        settleShell(6)
        assertTrue(progress.value in 0.01f..0.99f)
        val notice = bounds("notice")
        assertEquals(bounds("header").bottom, notice.top)
        assertEquals(notice.bottom, bounds("row").top)
    }

    private fun ComposeView.bounds(tag: String) =
        shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot
}
