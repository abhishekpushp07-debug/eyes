package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.CallStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Call counts and durations are independent fixture values.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallRowsShotsTest {
    @Test
    fun noticeAndThreadStateChangeTogether() {
        val cases =
            listOf(
                CallStatus.Missed(1) to "Missed voice call",
                CallStatus.Missed(3) to "3 missed voice calls",
                CallStatus.Dialing to "Calling…",
                CallStatus.Ended(67) to "1:07",
            )
        val state = mutableStateOf<CallStatus>(cases.first().first)
        withShell({
            StudioTheme(arrivalTitle.manifest.phone) {
                Column { ArrivalExamples.callNotice(state.value, arrivalTheme()) }
            }
        }) { view ->
            for ((status, expected) in cases) {
                state.value = status
                view.settleShell()
                val text = "$expected · 08:00"
                val card = view.shellNodes().mapNotNull { it.noticeDescription() }.single()
                assertEquals("Jo Carter, $text", card)
                assertTrue(text in view.shellText())
            }
        }
    }
}
