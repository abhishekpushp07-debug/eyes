package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.ui.phone.shell.LocalPhonePreview
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Vary the page origin, header size and incoming translation independently.
internal class HeaderClearanceTest {
    private val home = PhoneUiState<String>(locked = false)
    private val chat = PhoneReducer.reduce(home, PhoneAction.OpenApp(AppId("chat"), "thread"))
    private var state by mutableStateOf(chat)
    private var height by mutableStateOf(48.dp)
    private var mounted by mutableStateOf(true)
    private var incoming by mutableStateOf(true)

    @Composable
    private fun page() {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(23.dp))
            phonePage(state.pageLayout(), { arrivals() }, Modifier.weight(1f).testTag("page")) {
                CompositionLocalProvider(LocalPhonePreview provides true) {
                    Box(Modifier.fillMaxWidth().height(250.dp).reportPhoneHeader())
                }
                Column(Modifier.fillMaxSize().graphicsLayer {}) {
                    Spacer(Modifier.height(11.dp))
                    if (mounted) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(height)
                                .reportPhoneHeader()
                                .testTag("header"),
                        )
                    }
                    Box(Modifier.fillMaxSize().testTag("timeline"))
                }
            }
        }
    }

    @Composable
    private fun arrivals() {
        if (incoming) {
            Box(Modifier.fillMaxSize().testTag("slot"))
            Box(
                Modifier
                    .offset(y = (-20).dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("sliding"),
            )
        }
    }

    private fun ComposeView.bounds(tag: String) =
        shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot

    @Test
    fun headerChangesMoveTheWholeClippedSlotButArrivalsNeverMoveTheTimeline() {
        incoming = false
        withShell({ page() }) { view ->
            val timeline = view.bounds("timeline")
            incoming = true
            view.settleShell()
            assertEquals(timeline, view.bounds("timeline"))
            assertEquals(timeline, view.bounds("slot"))
            assertEquals(timeline.top, view.bounds("sliding").top)
            height = 86.dp
            view.settleShell()
            val bottom = view.bounds("header").bottom
            assertTrue(bottom > timeline.top)
            assertEquals(bottom, view.bounds("slot").top)
            assertEquals(bottom, view.bounds("sliding").top)
            assertEquals(view.bounds("page").bottom, view.bounds("slot").bottom)
        }
    }

    @Test
    fun removedPreviewAndRetainedHeadersCannotReserveSpace() {
        withShell({ page() }) { view ->
            assertEquals(view.bounds("header").bottom, view.bounds("slot").top)
            mounted = false
            view.settleShell()
            assertEquals(view.bounds("page"), view.bounds("slot"))
            mounted = true
            state = home
            view.settleShell()
            assertTrue(view.bounds("header").height > 0f)
            assertEquals(view.bounds("page"), view.bounds("slot"))
            state = chat
            view.settleShell()
            assertEquals(view.bounds("header").bottom, view.bounds("slot").top)
        }
    }
}
