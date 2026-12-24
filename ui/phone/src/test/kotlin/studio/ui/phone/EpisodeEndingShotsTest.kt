package studio.ui.phone

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.endingSurface
import studio.ui.phone.notify.Arrival
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Fixed story-independent timing samples.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EpisodeEndingShotsTest {
    @Test
    fun finalLineHasNoTapTargetAndContinueAppearsAlone() {
        val row = Arrival(8L, "final", "A", "Last")
        val ending = EpisodeEnding(row, EndingTiming(0L, 350L, 200L), EndingStage.HELD)
        val state = mutableStateOf(ending)
        var returned = false
        withShell({
            endingSurface(state.value, lockStyle(true), "Continue", {}) { returned = true }
        }) { view ->
            val held = view.shellNodes()
            assertEquals(1, held.count { it.noticeDescription()?.contains("Last") == true })
            assertTrue(held.none { it.config.getOrNull(SemanticsActions.OnClick) != null })
            state.value = ending.advance(2_500L).state
            view.settleShell()
            val button = view.shellNodes().single { it.config.getOrNull(SemanticsActions.OnClick) != null }
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertTrue(returned)
        }
    }
}
