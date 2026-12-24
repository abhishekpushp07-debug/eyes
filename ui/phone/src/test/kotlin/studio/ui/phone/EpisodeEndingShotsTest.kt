package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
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
        val label = "3 · A very long episode title that wraps on a narrow phone · Continue"
        var returned = false
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                endingSurface(state.value, lockStyle(true), label, {}) { returned = true }
            }
        }) { view ->
            view.resizeShell(360, 640)
            val held = view.shellNodes()
            val bounds = held.single { it.noticeDescription()?.contains("Last") == true }.boundsInRoot
            assertTrue(label !in view.shellText())
            assertTrue(held.none { it.config.getOrNull(SemanticsActions.OnClick) != null })
            state.value = ending.advance(2_500L).state
            view.settleShell()
            val ready = view.shellNodes()
            assertEquals(bounds, ready.single { it.noticeDescription()?.contains("Last") == true }.boundsInRoot)
            assertTrue(label in view.shellText())
            val button = ready.single { it.config.getOrNull(SemanticsActions.OnClick) != null }
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertTrue(returned)
        }
    }
}
