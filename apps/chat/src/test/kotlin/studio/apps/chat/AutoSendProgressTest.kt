package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.SendProgress
import studio.apps.chat.composer.autoSendProgress
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class AutoSendProgressTest {
    @Test
    fun resumeDrawsOnlyTheRemainingWaitAndTheNextLineGetsItsOwnClock() {
        var now = START
        val schedule = mutableStateOf(SendProgress(FIRST, TOTAL, HALF, false))
        withConversation(ChatViewport(WIDTH, HEIGHT), {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                autoSendProgress(schedule.value, Color.Red) { now }
            }
        }) { view ->
            view.checkPixels(WIDTH / TWO)
            now += HALF
            view.checkPixels(WIDTH)
            schedule.value = schedule.value.copy(paused = true)
            view.checkPixels(NONE)
            now += TOTAL
            schedule.value = schedule.value.copy(paused = false)
            view.checkPixels(WIDTH / TWO)
            now += HALF
            view.checkPixels(WIDTH)
            schedule.value = schedule.value.copy(committedInputs = NEXT)
            view.checkPixels(WIDTH / TWO)
            schedule.value = SendProgress(NEXT, START, START, false)
            view.checkPixels(WIDTH)
        }
    }

    private fun ComposeView.checkPixels(expected: Int) {
        layoutChat()
        val frame = captureChat()
        try {
            val painted = (NONE until frame.width).count { frame.getPixel(it, NONE) == Color.Red.toArgb() }
            assertEquals(expected, painted)
        } finally {
            frame.recycle()
        }
    }

    private companion object {
        const val WIDTH = 200
        const val HEIGHT = 40
        const val NONE = 0
        const val FIRST = 4
        const val NEXT = 5
        const val TWO = 2
        const val START = 0L
        const val TOTAL = 500L
        const val HALF = TOTAL / TWO
    }
}
