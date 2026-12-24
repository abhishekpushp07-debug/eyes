package studio.apps.chat

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.proof.PatienceHeader
import studio.apps.chat.proof.PatiencePips
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PatiencePipsShotsTest {
    @Test
    fun dimOneAtATimeAndHideBeforeAnyLoss() {
        for (lit in listOf(FULL, TWO, EMPTY, null)) {
            Shot.capture("patience-${lit ?: "hidden"}", ShotConfig(WIDTH, HEIGHT, dark = true)) {
                StudioTheme { PatienceHeader("Station desk", lit?.let { PatiencePips(it, FULL) }) }
            }
        }
    }

    private companion object {
        const val FULL = 3
        const val TWO = 2
        const val WIDTH = 360
        const val HEIGHT = 64
    }
}

private const val EMPTY = 0
