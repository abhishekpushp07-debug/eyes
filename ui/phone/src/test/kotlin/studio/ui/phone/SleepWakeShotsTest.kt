package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.screenMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Samples are the specified strip times in milliseconds.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SleepWakeShotsTest {
    @Test
    fun sleepAndWakeChangeOnlyLayerProperties() {
        val motion = SleepWake(false)
        val frame = mutableStateOf(motion.sleep(0L))
        var compositions = 0
        withShell({
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                screenMotion(frame) { Box(Modifier.fillMaxSize().background(Color.White)) }
                SideEffect { compositions++ }
            }
        }) { view ->
            val initial = compositions
            assertTrue(initial > 0)
            val strip = listOf(0L, 150L, 350L).map(motion::sleep) + listOf(0L, 200L, 800L).map(motion::wake)
            for (sample in strip) {
                frame.value = sample
                view.settleShell()
            }
            assertEquals(initial, compositions)
        }
    }
}
