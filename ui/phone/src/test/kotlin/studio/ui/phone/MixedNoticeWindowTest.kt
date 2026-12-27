package studio.ui.phone

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhonePageLayout
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.shellLayers
import studio.ui.phone.shell.threadNoticeSpace
import studio.ui.phone.shell.trackDesktopList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MixedNoticeWindowTest : BannerFixture() {
    private val other = AppId("other")
    private val chat = AppId("chat")
    private val thread = PhoneAction.OpenApp(chat, AppRoute(chat, ThreadId("thread")))
    private var state by mutableStateOf(PhoneReducer.reduce(PhoneUiState<AppRoute>(locked = false), thread))
    private val motion = WindowMotion(Rect.Zero, MotionTokens.Default.appOpen.spec, reduced = false)
    private val style = noticeStyle(false)
    private var pressed = false

    @Composable
    private fun page(backPreview: Boolean = false) {
        val list = state.pageLayout() == PhonePageLayout.ROOT_LIST
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(BAR.dp))
            phonePage(state.pageLayout(), {
                bannerOverlay(current, style, arrivalTheme().motion) { error("Unexpected notice action") }
            }, Modifier.weight(FULL).testTag("page")) {
                if (backPreview) {
                    val slots = ShellSlots<AppRoute>({}, {}, { window(list) }, {}, {})
                    shellLayers({ state }, slots) { error("Unexpected commit") }
                } else {
                    window(list)
                }
            }
            Spacer(Modifier.height(BAR.dp))
        }
    }

    @Composable
    private fun window(list: Boolean) {
        appWindow(true, motion) {
            trackDesktopList(currentIsRoot = list)
            key(if (list) other else chat) {
                if (list) Box(Modifier.fillMaxSize().testTag("list")) else conversation()
            }
        }
    }

    @Composable
    private fun conversation() {
        val wide = Modifier.fillMaxWidth()
        Column(Modifier.fillMaxSize().testTag("thread")) {
            Box(wide.reportPhoneHeader().height(HEADER.dp).testTag("header"))
            Box(wide.weight(FULL).threadNoticeSpace()) { Box(Modifier.fillMaxSize().testTag("history")) }
            Box(wide.height(FOOTER.dp).testTag("footer"), contentAlignment = Alignment.Center) {
                Box(wide.height(CONTROL.dp).testTag("control").clickable { pressed = true })
            }
        }
    }

    @Test
    fun returningFromAHeaderlessListMovesOnlyHistoryUntilTheBannerFinishesExiting() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            withShell({ StudioTheme { page() } }) { view ->
                view.settleShell(SETTLE)
                val page = view.bounds("page")
                val alert = view.alert()
                assertTrue(alert.height >= BAR)
                view.checkThread(page, alert.height)
                state = PhoneReducer.reduce(state, PhoneAction.OpenApp(other, AppRoute(other)))
                view.settleShell()
                assertEquals(page.top, view.alert().top)
                assertEquals(page.copy(top = page.top + alert.height), view.bounds("list"))

                state = PhoneReducer.reduce(state, thread)
                view.settleShell(FIRST_FRAME)
                view.checkThread(page, alert.height)
                assertEquals(alert, view.alert())
                view.settleShell(SETTLE)
                view.checkThread(page, alert.height)
                val point = view.bounds("control").center
                view.gesture(point.x, point.y)
                assertTrue(pressed)
                current.value = null
                view.settleShell()
                view.checkThread(page, alert.height)
                view.settleShell(SETTLE)
                view.checkThread(page, NO_GAP)
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    fun arrivalDuringBackKeepsTheHeaderClearAndCancellationRestoresTheThread() {
        current.value = null
        withShell({ StudioTheme { page(backPreview = true) } }) { view ->
            view.settleShell(SETTLE)
            val page = view.bounds("page")
            val back = (view.context as ComponentActivity).onBackPressedDispatcher
            back.dispatchOnBackStarted(BackEventCompat(ORIGIN, ORIGIN, ORIGIN, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(ORIGIN, ORIGIN, DRAG, BackEventCompat.EDGE_LEFT))
            view.settleShell()
            val header = view.bounds("header")
            assertTrue(header.top > page.top)
            current.value = notice
            view.settleShell()
            assertEquals(header.bottom, view.alert().top, PIXEL_TOLERANCE)
            view.settleShell(SETTLE)
            val alert = view.alert()
            assertEquals(header, view.bounds("header"))
            assertEquals(header.bottom, alert.top, PIXEL_TOLERANCE)
            assertEquals(alert.bottom, view.bounds("history").top, PIXEL_TOLERANCE)
            back.dispatchOnBackCancelled()
            view.settleShell()
            view.checkThread(page, view.alert().height)
            assertEquals(view.bounds("header").bottom, view.alert().top)
        }
    }

    private fun ComposeView.checkThread(
        page: Rect,
        gap: Float,
    ) {
        assertEquals(page, bounds("thread"))
        assertEquals(page.copy(bottom = page.top + HEADER), bounds("header"))
        assertEquals(page.copy(top = page.top + HEADER + gap, bottom = page.bottom - FOOTER), bounds("history"))
        assertEquals(page.copy(top = page.bottom - FOOTER), bounds("footer"))
        assertEquals(CONTROL.toFloat(), bounds("control").height)
    }

    private fun ComposeView.alert() = shellNodes().single { SemanticsProperties.LiveRegion in it.config }.boundsInRoot

    private fun ComposeView.bounds(tag: String) =
        shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot

    private companion object {
        const val ORIGIN = 0f
        const val DRAG = 0.97f
        const val PIXEL_TOLERANCE = 0.01f
        const val FIRST_FRAME = 1
        const val FULL = 1f
        const val NO_GAP = 0f
        const val LARGE = 2f
        const val BAR = 48
        const val HEADER = 63
        const val FOOTER = 66
        const val CONTROL = 54
        const val SETTLE = 50
    }
}
