package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.CallRow
import studio.ui.phone.notify.CallStatus
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.callPill
import studio.ui.phone.notify.callSurface
import kotlin.test.Test
import kotlin.test.assertEquals

// Call counts and durations are independent fixture values.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallRowsShotsTest {
    @Test
    fun noticeAndThreadStateChangeTogether() {
        val thread = ThreadId("phone")
        val row = mutableStateOf(CallRow(thread, "Contact", StoryClock(480), CallStatus.Missed(1)))
        val style = NoticeStyle<ThreadId>(noticeStyle(false).palette, {}) { it.preview }
        withShell({
            Column {
                callSurface(7L, row.value, style, Color.Red) {}
                callPill(row.value, thread, style.palette)
            }
        }) { view ->
            val states = listOf(CallStatus.Missed(1), CallStatus.Missed(3), CallStatus.Dialing, CallStatus.Ended(67))
            for (state in states) {
                row.value = row.value.copy(status = state)
                view.settleShell()
                val nodes = view.shellNodes()
                val card = nodes.mapNotNull { it.noticeDescription() }.single()
                val pill = nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.single()
                assertEquals("${row.value.detail} · 08:00", card)
                assertEquals(card, pill.text)
            }
        }
    }
}
