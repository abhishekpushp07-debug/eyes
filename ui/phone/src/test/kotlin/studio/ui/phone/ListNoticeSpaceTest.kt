package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import studio.kernel.ThreadId
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.trackDesktopList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ListNoticeSpaceTest {
    private val app = AppId("chat")
    private val home = PhoneUiState<AppRoute>(locked = false)
    private val inbox = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app, thread = null)))
    private var state by mutableStateOf(inbox)
    private val list = LazyListState(FIRST, OFFSET_PX)
    private val banner = mutableStateOf<Arrival<String>?>(null)
    private val style = noticeStyle(false)
    private val short = Arrival(FIRST_NOTICE, "thread", "Jo", "Are you free?")
    private val tall = short.copy(seq = FIRST_NOTICE.inc(), preview = "Are you free?\nPlease call me.")
    private var tapped: Int? = null

    @Composable
    private fun page(
        retained: Boolean = false,
        incoming: Boolean = false,
    ) {
        val alerts: @Composable () -> Unit = {
            bannerOverlay(banner, style, BannerMotion(IMMEDIATE, reduceMotion = true)) { error("Banner tapped") }
        }
        phonePage(state.pageLayout(), alerts, Modifier.fillMaxSize()) {
            trackDesktopList(retained)
            trackDesktopList(incoming)
            Column(Modifier.fillMaxSize()) {
                BasicText(
                    "Inbox",
                    Modifier
                        .fillMaxWidth()
                        .reportPhoneHeader()
                        .height(HEADER.dp)
                        .testTag("header"),
                )
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    items(ROWS) { index ->
                        val row = Modifier.fillMaxWidth().height(ROW.dp).testTag("row-$index")
                        BasicText("Conversation $index", row.clickable { tapped = index })
                    }
                }
            }
        }
    }

    @Test
    fun cancellingAReplacementKeepsTheOutgoingInboxClearUntilItsLastRegistrationLeaves() {
        state = home
        var retained by mutableStateOf(true)
        var incoming by mutableStateOf(false)
        withShell({ page(retained, incoming) }) { view ->
            val header = view.bounds("header")
            val original = view.checkRow(header)
            banner.value = tall
            val inset = view.checkRow(header)
            incoming = true
            assertEquals(inset, view.checkRow(header))
            incoming = false
            assertEquals(inset, view.checkRow(header))
            retained = false
            view.settleShell()
            assertEquals(original, view.bounds("row-$FIRST"))
        }
    }

    @Test
    fun resizingBannersPreserveTheHeaderScrollAnchorAndFirstRowTaps() {
        withShell({ page() }) { view ->
            val header = view.bounds("header")
            val original = view.checkRow(header)
            banner.value = short
            val single = view.checkRow(header)
            banner.value = tall
            val expanded = view.checkRow(header)
            assertTrue(expanded.top > single.top)
            banner.value = short
            assertEquals(single, view.checkRow(header))
            banner.value = null
            assertEquals(original, view.checkRow(header))

            // Retain the outgoing list while navigating. A thread overlays its timeline as usual.
            banner.value = tall
            assertEquals(expanded, view.checkRow(header))
            state = PhoneReducer.reduce(state, PhoneAction.Push(AppRoute(app, ThreadId("thread"))))
            view.settleShell()
            assertEquals(header, view.bounds("header"))
            assertEquals(header.bottom, view.alert().top)
            assertEquals(original, view.bounds("row-$FIRST"))
        }
    }

    @Test
    fun replacementClearsTheRowOnItsFirstFrameAndYieldsToItInAShortWindow() {
        banner.value = short
        withShell({ page() }) { view ->
            val fullHeight = view.height
            val header = view.bounds("header")
            val first = view.alert()
            banner.value = tall
            view.settleShell(ONE_FRAME)
            val replacement = view.alert()
            val expanded = view.bounds("row-$FIRST")
            assertEquals(header, view.bounds("header"))
            assertTrue(replacement.height > first.height)
            assertTrue(replacement.top >= header.bottom && expanded.top >= replacement.bottom)

            view.resizeShell(view.width, SHORT_HEIGHT_PX)
            assertEquals(header, view.bounds("header"))
            val row = view.bounds("row-$FIRST")
            assertEquals(header.bottom, row.top)
            assertEquals(view.height.toFloat(), row.bottom)
            view.tapRow(row)

            view.resizeShell(view.width, fullHeight)
            assertEquals(expanded, view.checkRow(header))
            assertEquals(replacement, view.alert())
        }
    }

    private fun ComposeView.checkRow(header: Rect): Rect {
        settleShell()
        assertEquals(header, bounds("header"))
        assertEquals(FIRST, list.firstVisibleItemIndex)
        assertEquals(OFFSET_PX, list.firstVisibleItemScrollOffset)
        val row = bounds("row-$FIRST")
        assertTrue(!row.isEmpty && row.top >= header.bottom)
        if (banner.value != null) {
            val card = alert()
            assertTrue(!card.isEmpty && card.top >= header.bottom)
            assertTrue(row.top >= card.bottom)
        }
        tapRow(row)
        return row
    }

    private fun ComposeView.tapRow(row: Rect) {
        tapped = null
        tap(row.center)
        assertEquals(FIRST, tapped)
    }

    private fun ComposeView.alert() =
        shellNodes().single { it.config.contains(SemanticsProperties.LiveRegion) }.boundsInRoot

    private fun ComposeView.bounds(tag: String) =
        shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot

    private fun ComposeView.tap(point: Offset) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_META)
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            settleShell()
        }
    }

    private companion object {
        const val FIRST = 7
        const val OFFSET_PX = 9
        const val FIRST_NOTICE = 1L
        const val ONE_FRAME = 1
        const val SHORT_HEIGHT_PX = 100
        const val ROWS = 60
        const val HEADER = 56
        const val ROW = 72
        const val IMMEDIATE = 0
        const val NO_META = 0
    }
}
