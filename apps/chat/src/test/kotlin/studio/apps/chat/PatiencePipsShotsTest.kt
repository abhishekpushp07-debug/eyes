package studio.apps.chat

import androidx.compose.runtime.rememberUpdatedState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.proof.PatiencePips
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.threadHeader
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PatiencePipsShotsTest {
    @Test
    fun dimOneAtATimeAndHideBeforeAnyLoss() {
        val words = HeaderWords("online", { it }, { it.joinToString() }, { a, b -> "$a $b" })
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        val header = HeaderState(sampleRow(TWO).label.copy(title = "Station desk"))
        for (lit in listOf(FULL, TWO, EMPTY, null)) {
            Shot.capture("patience-${lit ?: "hidden"}", ShotConfig(WIDTH, HEIGHT, dark = true)) {
                StudioTheme(dark = true) {
                    val pips = lit?.let { PatiencePips(it, FULL) }
                    threadHeader(rememberUpdatedState(header), sampleStyle(dark = true), words, actions, pips)
                }
            }
        }
    }

    private companion object {
        const val FULL = 3
        const val TWO = 2
        const val EMPTY = 0
        const val WIDTH = 360
        const val HEIGHT = 64
    }
}
