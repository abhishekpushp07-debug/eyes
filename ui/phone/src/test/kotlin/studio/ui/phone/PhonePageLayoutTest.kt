package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.LocalPhonePreview
import studio.ui.phone.shell.Overlay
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
internal class PhonePageLayoutTest {
    private val app = AppId("chat")
    private val home = PhoneUiState<Any>(locked = false)
    private val inbox = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app)))
    private var state by mutableStateOf(inbox)
    private var previewOnly by mutableStateOf(true)

    @Composable
    private fun page() {
        val alert: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().height(ALERT.dp).testTag("alert"))
        }
        phonePage(state.pageLayout(), alert, Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalPhonePreview provides previewOnly) {
                trackDesktopList(currentIsRoot = true)
            }
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .reportPhoneHeader()
                        .height(HEADER.dp)
                        .testTag("header"),
                )
                Box(Modifier.fillMaxSize().testTag("row"))
            }
        }
    }

    @Test
    fun theSameMountedHeaderReleasesAndRecoversItsSlotAcrossCoveringStates() {
        val modal = Overlay("prompt", required = false, coversContext = true)
        val pinned = inbox.copy(overlay = modal.copy(pinned = true))
        withShell({ page() }) { view ->
            view.checkPage(inbox, HEADER, BELOW_ALERT)
            view.checkPage(inbox.copy(overlay = modal), ORIGIN)
            view.checkPage(inbox.copy(scene = PlaceId("scene")), null)
            view.checkPage(inbox.copy(locked = true), ORIGIN)
            view.checkPage(pinned, HEADER, BELOW_ALERT)
        }
    }

    @Test
    fun onlyTheRootListMovesTheRowWhenTheActiveAppRouteChanges() {
        val thread = PhoneReducer.reduce(inbox, PhoneAction.Push(AppRoute(app, ThreadId("thread"))))
        val opaque = PhoneReducer.reduce(inbox, PhoneAction.Push("custom"))
        withShell({ page() }) { view ->
            view.checkPage(inbox, HEADER, BELOW_ALERT)
            view.checkPage(thread, HEADER)
            view.checkPage(inbox, HEADER, BELOW_ALERT)
            view.checkPage(opaque, HEADER)
            view.checkPage(inbox, HEADER, BELOW_ALERT)
        }
    }

    @Test
    fun homeCanBorrowTheOutgoingListSlotOnlyWhileItIsLiveAndUnlocked() {
        previewOnly = false
        withShell({ page() }) { view ->
            view.checkPage(home, HEADER, BELOW_ALERT)
            view.checkPage(home.copy(locked = true), ORIGIN)
            view.checkPage(home, HEADER, BELOW_ALERT)
            previewOnly = true
            view.checkPage(home, ORIGIN)
        }
    }

    private fun ComposeView.checkPage(
        next: PhoneUiState<Any>,
        alertTop: Int?,
        rowTop: Int = HEADER,
    ) {
        state = next
        settleShell()
        val nodes = shellNodes()

        fun tagged(tag: String) = nodes.filter { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
        assertEquals(HEADER.toFloat(), tagged("header").single().boundsInRoot.bottom, "Header in $next")
        assertEquals(rowTop.toFloat(), tagged("row").single().boundsInRoot.top, "Row in $next")
        val alerts = tagged("alert")
        if (alertTop == null) {
            assertTrue(alerts.isEmpty(), "Scene retained an in-page alert")
        } else {
            assertEquals(alertTop.toFloat(), alerts.single().boundsInRoot.top, "Alert in $next")
        }
    }

    private companion object {
        const val ORIGIN = 0
        const val HEADER = 56
        const val ALERT = 72
        const val BELOW_ALERT = HEADER + ALERT
    }
}
