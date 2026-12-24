package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.MountedIdle
import studio.apps.chat.live.Nudge
import studio.apps.chat.live.NudgeTarget
import studio.apps.chat.live.nudgeGlow
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Centre and edge pixels at the middle and end of an 800 ms nudge.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MountedNudgeTest {
    @Test
    fun oneShimmerCrossesTheOptionsWhileProofBrightensAcrossItsFullWidth() {
        var now = 0L
        val idle = MountedIdle { now }
        val frames = BroadcastFrameClock()
        withConversation(content = {
            StudioTheme(reduceMotion = false) {
                Box(Modifier.fillMaxSize().background(Color.Black).nudgeGlow(idle, Color.Red))
            }
        }) { view ->
            for (target in listOf(NudgeTarget.OPTIONS, NudgeTarget.PROOF)) {
                runBlocking(frames) {
                    val job = launch(start = CoroutineStart.UNDISPATCHED) { idle.show(Nudge(target, 0L)) }
                    now = 400L
                    frames.sendFrame(now)
                    yield()
                    view.layoutChat()
                    val frame = view.captureChat()
                    assertTrue(frame.getPixel(frame.width / 2, 1) != Color.Black.toArgb())
                    assertEquals(target == NudgeTarget.OPTIONS, frame.getPixel(1, 1) == Color.Black.toArgb())
                    frame.recycle()
                    assertEquals(1f, idle.scale)
                    now = 800L
                    frames.sendFrame(now)
                    yield()
                    job.join()
                }
                assertNull(idle.displayed)
            }
        }
    }
}
